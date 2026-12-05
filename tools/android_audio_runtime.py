"""Pack the pinned ARM64 Android tools into the unsigned APK."""
import hashlib
import io
import json
from pathlib import Path
import shutil
import stat
import sys
import tempfile
import urllib.request
import zipfile

ROOT = Path(__file__).resolve().parents[1]
CACHE = ROOT / ".build/android-media"
ABI = "arm64-v8a"
BASE = "https://repo.maven.apache.org/maven2/io/github/deniscerri/youtubedl-android"
AARS = {
    "library": "c5fdca03d5b82e838fa846783e57eb0a48d3a930070f2ade50402b6c37cad61c",
    "ffmpeg": "b4e321b93b4d70d2eea3b706b36b5b10618dfc0cec6eb0cc261c3d4fad88df54",
}
WHEELS = {
    "yt-dlp": ("2026.11.23", "e9188e0c559905f7ee05acc1ba0b6fb3f310e7565bf6dea5f62b5300e0775e35"),
    "yt-dlp-ejs": ("0.8.0", "79300e5fca7f937a1eeede11f0456862c1b41107ce1d726871e0207424f4bdb4"),
}


def checksum(path):
    with path.open("rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()


def fetch(name, url, digest):
    path = CACHE / name
    if path.is_file() and checksum(path) == digest:
        return path
    pending = path.with_suffix(".partial")
    try:
        with urllib.request.urlopen(url, timeout=90) as src, pending.open("wb") as dest:
            shutil.copyfileobj(src, dest)
        if checksum(pending) != digest:
            raise ValueError(f"SHA-256 incorrecto para {name}")
        pending.replace(path)
    finally:
        pending.unlink(missing_ok=True)
    return path


COMPACT_SHA = {
    "library": "432bdd2780034d522680b4848f1028d4fde436580bb63079137185fb6463d391",
    "ffmpeg": "a338c69d0f9522bfc73c529c6383f6db7a578a27ef19a82c1e0e3773f18415c8",
    "ort": "9c1404e25de96e5e4fcb652d8f5521dc8c0b7f18426781f8a1a9eb94301acc52",
}


def android_slice(component, name, url, digest):
    compact = CACHE / (component+"-arm64.zip")
    if compact.exists() and checksum(compact) == COMPACT_SHA[component]:
        return compact
    original = fetch(name, url, digest)
    pending = compact.with_suffix(".partial")
    try:
        with zipfile.ZipFile(original) as full, zipfile.ZipFile(pending, "w") as dest:
            for entry in sorted(full.namelist()):
                if (entry.startswith(f"jni/{ABI}/") and not entry.endswith("/")) or (component == "ort" and entry == "classes.jar"):
                    dest.writestr(zipfile.ZipInfo(entry), full.read(entry))
        if checksum(pending) != COMPACT_SHA[component]:
            raise ValueError(f"Componente Android incorrecto: {component}")
        pending.replace(compact)
        original.unlink()
    finally:
        pending.unlink(missing_ok=True)
    return compact


def ort():
    return android_slice("ort", "ort.aar", "https://repo.maven.apache.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/1.23.2/onnxruntime-android-1.23.2.aar",
                 "82048d1f462218adae4ba76477089ab0ba76093d84f733540066db1a8ba6b827")


def pack(apk):
    CACHE.mkdir(exist_ok=True)
    with tempfile.TemporaryDirectory(dir=CACHE) as scratch, zipfile.ZipFile(apk, "a") as app:
        for name in ("libmidi.so", "liboboe.so", "libc++_shared.so"):
            app.write(ROOT / "lib/mididriver" / name, f"lib/{ABI}/{name}", zipfile.ZIP_DEFLATED)
        for library in sorted((ROOT / "lib/fluidsynth").glob("*.so")):
            app.write(library, f"lib/{ABI}/{library.name}", zipfile.ZIP_DEFLATED)
        app.write(ROOT / "native/pitch/libbmspitch.so", f"lib/{ABI}/libbmspitch.so", zipfile.ZIP_DEFLATED)
        payload = Path(scratch) / "engine.zip"
        links = {}
        with zipfile.ZipFile(payload, "w", zipfile.ZIP_DEFLATED, compresslevel=5) as engine:
            for artifact, digest in AARS.items():
                source = android_slice(artifact, artifact+"19.aar", f"{BASE}/{artifact}/0.19.0/{artifact}-0.19.0.aar", digest)
                with zipfile.ZipFile(source) as aar:
                    prefix = f"jni/{ABI}/"
                    for member in aar.namelist():
                        if not member.startswith(prefix) or member.endswith("/"):
                            continue
                        name = member[len(prefix):]
                        if not name.endswith(".zip.so"):
                            app.writestr(f"lib/{ABI}/{name}", aar.read(member), zipfile.ZIP_DEFLATED)
                            continue
                        folder = "python/" if artifact == "library" else "ffmpeg/"
                        with zipfile.ZipFile(io.BytesIO(aar.read(member))) as archive:
                            for item in archive.infolist():
                                if item.is_dir():
                                    continue
                                filename = folder + item.filename
                                content = archive.read(item)
                                if stat.S_ISLNK(item.external_attr >> 16):
                                    links[filename] = content.decode()
                                else:
                                    engine.writestr(filename, content)
            for package, (version, digest) in WHEELS.items():
                wheel = CACHE / f"{package}-{version}.whl"
                if not wheel.exists() or checksum(wheel) != digest:
                    with urllib.request.urlopen(f"https://pypi.org/pypi/{package}/{version}/json") as response:
                        url = next(x["url"] for x in json.load(response)["urls"] if x["digests"]["sha256"] == digest)
                    fetch(wheel.name, url, digest)
                with zipfile.ZipFile(wheel) as archive:
                    for name in archive.namelist():
                        if not name.endswith("/"):
                            engine.writestr("modules/"+name, archive.read(name))
            engine.writestr("links.json", json.dumps(links))
        with zipfile.ZipFile(ort()) as runtime:
            for name in ("libonnxruntime.so", "libonnxruntime4j_jni.so"):
                app.writestr(f"lib/{ABI}/{name}", runtime.read(f"jni/{ABI}/{name}"), zipfile.ZIP_DEFLATED)
        for source in ("vocals","drums","bass"):
            app.write(ROOT / f"lib/umxhq/{source}.onnx", f"assets/umxhq/{source}.onnx", zipfile.ZIP_DEFLATED)
        app.write(payload, "assets/native_audio/engine.zip")
        revision = "|".join([*AARS.values(), *(digest for _, digest in WHEELS.values()), "payload-v1"])
        app.writestr("assets/native_audio/revision", hashlib.sha256(revision.encode("ascii")).hexdigest())


if __name__ == "__main__":
    if sys.argv[1] == "--classpath":
        CACHE.mkdir(exist_ok=True)
        with zipfile.ZipFile(ort()) as runtime:
            (CACHE/"ort.jar").write_bytes(runtime.read("classes.jar"))
    else:
        pack(sys.argv[1])

