"""Fetch one public YouTube track into this private job directory."""
import json
from pathlib import Path
import shutil
import sys
from yt_dlp import YoutubeDL

limit = 512 * 1024**2
def space(progress):
    if progress.get("downloaded_bytes", 0) > limit or shutil.disk_usage(".").free < 32*1024**2:
        raise OSError("BMS_STORAGE_LIMIT")

def allowed(info, *, incomplete):
    if info.get("is_live") or info.get("live_status") == "is_upcoming":
        return "BMS_LIVE"

options = {
    "format": "bestaudio/best",
    "noplaylist": True, "cachedir": False, "quiet": True, "noprogress": True,
    "socket_timeout": 20, "retries": 2, "fragment_retries": 2,
    "outtmpl": {"default": "source.%(ext)s"}, "fixup": "never", "hls_prefer_native": True,
    "max_filesize": limit, "match_filter": allowed, "progress_hooks": [space],
    "js_runtimes": {"quickjs": {"path": sys.argv[2]}},
}
with YoutubeDL(options) as dl:
    song = dl.extract_info(sys.argv[1], download=True)
    path = Path(dl.prepare_filename(song))
    if not path.is_file():
        raise ValueError("BMS_LIVE" if song.get("is_live") or song.get("live_status")=="is_upcoming" else "BMS_STORAGE_LIMIT")
    Path("info.json").write_text(json.dumps({"title":song["title"], "file":path.name,
                                             "codec":song.get("acodec","")}), encoding="utf-8")

