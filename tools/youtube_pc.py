"""B-Music Studio. Local YouTube audio companion for a trusted home network."""
import hashlib
import hmac
import ipaddress
import json
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
import re
import secrets
import shutil
import socket
import subprocess
import sys
import tempfile
import threading
import time
from urllib.parse import parse_qs, quote, urlsplit

ROOT = Path(__file__).resolve().parents[1]
WORK = ROOT / ".build" / "youtube-jobs"
PORT = 48371
slot = threading.Lock()


def canonical_video(link):
    url = urlsplit(link.strip())
    host = url.hostname
    if url.scheme not in ("https", "http"):
        raise ValueError()
    if host == "youtu.be":
        video = url.path[1:]
    elif host in ("youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com"):
        if url.path == "/watch":
            video = parse_qs(url.query).get("v", [""])[0]
        else:
            match = re.fullmatch(r"/(?:shorts|live|embed)/([A-Za-z0-9_-]{11})/?", url.path)
            video = match[1] if match else ""
    else:
        raise ValueError()
    if not re.fullmatch(r"[A-Za-z0-9_-]{11}", video):
        raise ValueError()
    return "https://www.youtube.com/watch?v=" + video


def download(url, folder, original=False):
    import imageio_ffmpeg
    subprocess.run([sys.executable, "-m", "yt_dlp", "--ignore-config", "--no-cache-dir",
                    "--no-playlist", "--match-filter", "!is_live", "--no-progress",
                    "--socket-timeout", "20", "--retries", "2", "--js-runtimes", "node",
                    "-f", "bestaudio/best", "-o", "source.%(ext)s",
                    "--print-to-file", "after_move:%(title)j", "title.json",
                    "--", url], cwd=folder, check=True, timeout=600)
    source, = folder.glob("source.*")
    target = folder / ("result.m4a" if original else "result.mp3")
    codec = ["-c:a", "copy"] if original else ["-c:a", "libmp3lame", "-q:a", "0"]
    subprocess.run([imageio_ffmpeg.get_ffmpeg_exe(), "-nostdin", "-v", "error", "-i", str(source),
                    "-map", "0:a:0", "-vn", *codec,
                    str(target)], check=True, timeout=600)
    return target, json.loads((folder / "title.json").read_text(encoding="utf-8").strip())


class Companion(BaseHTTPRequestHandler):
    def reply(self, code, text):
        data = text.encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_POST(self):
        self.connection.settimeout(20)
        if self.path == "/stems":
            from stem_server import handle
            return handle(self, ROOT, WORK, slot)
        if self.path != "/audio":
            return self.reply(404, "Ruta desconocida.")
        try:
            size = int(self.headers.get("Content-Length", "0"))
            if not 0 < size <= 4096:
                raise ValueError()
            body = self.rfile.read(size)
            stamp = self.headers.get("X-BMS-Time", "")
            signed = hmac.new(self.server.key, stamp.encode("ascii")+b"\n"+body, hashlib.sha256).hexdigest()
            if not hmac.compare_digest(signed, self.headers.get("X-BMS-Sign", "")):
                return self.reply(403, "Comprueba el código de la PC.")
            payload = body.decode("utf-8")
            original = payload.startswith("original\n")
            url = canonical_video(payload[9:] if original else payload)
        except (ValueError, UnicodeError):
            return self.reply(400, "Pega el enlace de un vídeo de YouTube.")
        if not slot.acquire(blocking=False):
            return self.reply(409, "La PC está preparando otra pista.")
        try:
            with tempfile.TemporaryDirectory(dir=WORK) as temp:
                try:
                    path, title = download(url, Path(temp), original)
                except (OSError, ValueError, subprocess.SubprocessError):
                    return self.reply(502, "La PC no pudo descargar o convertir este vídeo. Consulta su ventana.")
                self.send_response(200)
                self.send_header("Content-Type", "audio/mp4" if original else "audio/mpeg")
                self.send_header("Content-Length", str(path.stat().st_size))
                self.send_header("X-BMS-Title", quote(title[:100], safe=""))
                self.end_headers()
                with path.open("rb") as audio:
                    shutil.copyfileobj(audio, self.wfile, 65536)
        finally:
            slot.release()


def main():
    WORK.mkdir(parents=True, exist_ok=True)
    code_file = WORK.parent / "youtube-pairing.txt"
    if not code_file.exists():
        code_file.write_text(secrets.token_hex(6), encoding="ascii")
    code = code_file.read_text(encoding="ascii").strip()
    with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as sock:
        sock.connect(("192.0.2.1", 9))
        host = sock.getsockname()[0]
    if not ipaddress.ip_address(host).is_private:
        raise SystemExit("Conecta la PC a tu red local privada.")
    with ThreadingHTTPServer((host, PORT), Companion) as server:
        server.key = code.encode("ascii")
        print(f"En BMS: Karaoke > Preparar acompañamiento, o Importar > Enlace de YouTube\nPC: {host}\nCódigo: {code}\nDeja esta ventana abierta durante las descargas.", flush=True)
        server.serve_forever()


if __name__ == "__main__":
    main()
