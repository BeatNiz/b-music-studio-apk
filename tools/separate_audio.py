"""Local CPU worker. Keep four aligned PCM sources and render a practice mix."""
import argparse
import contextlib
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import uuid
import wave

ROOT = Path(__file__).resolve().parents[1]
CACHE = ROOT / ".build" / "demucs-stems-v2"
RATE = 44100
CHANNELS = 2
SOURCES = ("vocals", "bass", "drums", "other")
LIMIT_SECONDS = 1800
CACHE_BYTES = 2 * 1024**3


def writer(path):
    stream = wave.open(str(path), "wb")
    stream.setparams((2, 2, RATE, 0, "NONE", "not compressed"))
    return stream


def prune(required):
    entries = sorted((p for p in CACHE.iterdir() if p.is_dir() and
                      len(p.name.split("-")[0]) == 64 and not p.is_symlink()),
                     key=lambda p: p.stat().st_mtime)
    sizes = {p: sum(f.stat().st_size for f in p.glob("*.wav")) for p in entries}
    total = sum(sizes.values())
    for p in entries:
        if total + required <= CACHE_BYTES:
            break
        shutil.rmtree(p)
        total -= sizes[p]


def split(source, output, model, torch, np):
    # Overlap a quarter second between consecutive model windows.
    window, overlap = RATE * 6, RATE // 4
    fade = np.linspace(0, 1, overlap, dtype=np.float32)[None, :, None]
    with wave.open(str(source), "rb") as reader, contextlib.ExitStack() as stack:
        writers = [stack.enter_context(writer(output / (s + ".wav"))) for s in model.sources]
        pending = None
        at = 0
        while at < reader.getnframes():
            reader.setpos(at)
            raw = reader.readframes(window)
            data = np.frombuffer(raw, "<i2").reshape(-1, 2).astype(np.float32).T / 32768
            frames = data.shape[1]
            signal = torch.from_numpy(data.copy())
            mean = signal.mean()
            scale = signal.mean(0).std(unbiased=False).clamp(min=0.0001)
            norm = (signal - mean) / scale
            # Padding also keeps the STFT valid for very short excerpts.
            norm = torch.nn.functional.pad(norm, (0, max(0, RATE - frames)))
            with torch.inference_mode():
                pred = model(norm[None])[0, :, :, :frames] * scale + mean / len(writers)
            pcm = pred.transpose(1, 2).contiguous().numpy()
            if pending is not None:
                pcm[:, :overlap] = pending * (1 - fade) + pcm[:, :overlap] * fade
            last = at + frames >= reader.getnframes()
            count = frames if last else frames - overlap
            for lane, out in zip(pcm, writers):
                out.writeframesraw(np.clip(np.rint(lane[:count] * 32768), -32768, 32767).astype("<i2").tobytes())
            if last:
                break
            pending = pcm[:, count:].copy()
            at += count


def render(directory, destination, stem, level, np, start=0, end=0):
    with contextlib.ExitStack() as stack:
        original = stack.enter_context(wave.open(str(directory / "mix.wav"), "rb"))
        part = stack.enter_context(wave.open(str(directory / (stem + ".wav")), "rb"))
        out = stack.enter_context(writer(destination))
        offset = round(start * RATE / 1000)
        stop = min(original.getnframes(), round(end * RATE / 1000)) if end else original.getnframes()
        if offset >= stop:
            raise ValueError("La muestra empieza fuera de la canción.")
        original.setpos(offset)
        part.setpos(offset)
        while original.tell() < stop:
            block = original.readframes(min(8192, stop - original.tell()))
            if not block:
                break
            samples = np.frombuffer(block, "<i2").astype(np.float32)
            estimate = np.frombuffer(part.readframes(len(block) // (CHANNELS * 2)), "<i2")
            mixed = samples - estimate * (1 - level / 100)
            out.writeframesraw(np.clip(np.rint(mixed), -32768, 32767).astype("<i2").tobytes())



def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("source", type=Path)
    parser.add_argument("target", type=Path)
    parser.add_argument("digest")
    parser.add_argument("stem", choices=SOURCES[:3])
    parser.add_argument("level", type=int)
    parser.add_argument("start", type=int)
    parser.add_argument("end", type=int)
    opts = parser.parse_args()
    import numpy as np
    import re
    if not re.fullmatch("[0-9a-f]{64}", opts.digest) or not 0 <= opts.level <= 100:
        raise ValueError("Invalid selection")
    os.environ["TORCH_HOME"] = str(ROOT / ".build" / "demucs-model")
    CACHE.mkdir(exist_ok=True)
    target = CACHE / f"{opts.digest}-{opts.start}-{opts.end}"
    full = CACHE / f"{opts.digest}-0-0"
    if opts.end and full.is_dir():
        os.utime(full, None)
        render(full, opts.target, opts.stem, opts.level, np, opts.start, opts.end)
        return
    if not target.exists():
        import imageio_ffmpeg
        import torch
        from torchaudio.pipelines import HDEMUCS_HIGH_MUSDB_PLUS
        torch.set_num_threads(min(4, os.cpu_count() or 1))
        decoded = opts.target.parent / f"decoded-{uuid.uuid4().hex}.wav"
        duration = (opts.end - opts.start) / 1000 if opts.end else LIMIT_SECONDS + 1
        args = [imageio_ffmpeg.get_ffmpeg_exe(), "-nostdin", "-v", "error",
                "-protocol_whitelist", "file,pipe", "-format_whitelist", "mov,mp3,wav,flac,ogg,aac,matroska,amr,asf",
                "-ss", str(opts.start / 1000), "-i", str(opts.source), "-map", "0:a:0", "-vn",
                "-t", str(duration), "-ar", str(RATE), "-ac", "2", "-c:a", "pcm_s16le", str(decoded)]
        subprocess.run(args, check=True, timeout=180)
        with wave.open(str(decoded), "rb") as f:
            frames = f.getnframes()
        if not 0 < frames <= RATE * LIMIT_SECONDS:
            raise ValueError("La canción debe durar entre un instante y 30 minutos.")
        prune(frames * 20 + 1024)
        if shutil.disk_usage(CACHE).free < frames * 20 + 128*1024**2:
            raise OSError("Espacio insuficiente en la PC.")
        model = HDEMUCS_HIGH_MUSDB_PLUS.get_model().eval()
        with tempfile.TemporaryDirectory(dir=opts.target.parent) as tmp:
            staged = Path(tmp) / "stems"
            staged.mkdir()
            split(decoded, staged, model, torch, np)
            decoded.rename(staged / "mix.wav")
            staged.rename(target)
    os.utime(target, None)
    render(target, opts.target, opts.stem, opts.level, np)


if __name__ == "__main__":
    main()
