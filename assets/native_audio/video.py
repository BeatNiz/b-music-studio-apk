"""Discover selectable video streams or fetch one plus yt-dlp's best audio."""
import json
from pathlib import Path
import re
import shutil
import sys
from yt_dlp import YoutubeDL

url, runtime, selection = sys.argv[1:]
limit = 512 * 1024**2

def check_space(progress):
    if progress.get("downloaded_bytes", 0) > limit or shutil.disk_usage(".").free < 32 * 1024**2:
        raise OSError("BMS_STORAGE_LIMIT")

options = {
    "format": "bestaudio/best", "noplaylist": True, "cachedir": False,
    "quiet": True, "noprogress": True, "socket_timeout": 20, "retries": 2,
    "fragment_retries": 2, "fixup": "never", "hls_prefer_native": True,
    "js_runtimes": {"quickjs": {"path": runtime}}, "max_filesize": limit,
    "progress_hooks": [check_space],
}
with YoutubeDL(options) as dl:
    info = dl.extract_info(url, download=False)
if info.get("is_live") or info.get("live_status") == "is_upcoming":
    raise ValueError("BMS_LIVE")
formats = [f for f in info["formats"] if f.get("height") and f.get("width")
           and f.get("vcodec") not in (None, "none") and not f.get("has_drm")
           and re.fullmatch(r"[A-Za-z0-9_-]+", f["format_id"])]
if selection == "list":
    result = {"title": info["title"], "formats": [
        {k: f.get(k) for k in ("format_id","width","height","fps","vcodec")} for f in formats]}
else:
    video = next((f for f in formats if f["format_id"] == selection), None)
    if not video:
        raise ValueError("BMS_QUALITY")
    audio = next(f for f in info["formats"] if f["format_id"] == info["format_id"])
    def fetch(fmt, name):
        opts = dict(options, outtmpl=name, format=fmt["format_id"])
        with YoutubeDL(opts) as dl:
            item = dict(info)
            for key in ("requested_formats","requested_downloads","filepath","_filename"):
                item.pop(key, None)
            item.update(fmt)
            dl.process_info(item)
        if not Path(name).is_file() or not Path(name).stat().st_size:
            raise OSError("BMS_STORAGE_LIMIT")
    fetch(video, "video.stream")
    separate = video["format_id"] != audio["format_id"]
    if separate:
        fetch(audio, "audio.stream")
    result = {"title": info["title"], "separate": separate}
Path("video.json").write_text(json.dumps(result),encoding="utf-8")
