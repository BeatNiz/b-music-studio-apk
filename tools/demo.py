"""Prepare the bundled PCM sample for the player, mixer and practice tools."""
from pathlib import Path
import shutil
import subprocess

ffmpeg = shutil.which("ffmpeg")
if not ffmpeg:
    from imageio_ffmpeg import get_ffmpeg_exe
    ffmpeg = get_ffmpeg_exe()

root = Path(__file__).resolve().parents[1]
subprocess.run([ffmpeg, "-nostdin", "-v", "error", "-y", "-i",
                str(root / "artwork/demo/Test track.mp3"), "-map", "0:a:0",
                "-map_metadata", "-1", "-c:a", "pcm_s16le",
                str(root / "assets/test_track.wav")], check=True)
