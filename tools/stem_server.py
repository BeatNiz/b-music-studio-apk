"""Authenticate a single audio upload before starting the local separation worker."""
import hashlib
import hmac
import os
from pathlib import Path
import re
import select
import shutil
import socket
import subprocess
import tempfile
import time


def handle(handler, root, work, slot):
    python = root / ".build/ia-pc/Scripts/python.exe"
    if not python.is_file():
        return handler.reply(503, "Abre Acompañamientos en la PC.")
    try:
        size = int(handler.headers["Content-Length"])
        params = handler.headers["X-BMS-Params"]
        stem, level, start, end, digest, nonce = params.split(":")
        signed = f"stems-v1:{size}:{params}".encode("ascii")
        expected = hmac.new(handler.server.key, signed, hashlib.sha256).hexdigest()
        if not hmac.compare_digest(expected, handler.headers.get("X-BMS-Sign", "")):
            return handler.reply(403, "Comprueba el código de la PC.")
        level, start, end = int(level), int(start), int(end)
        if not (0 < size <= 256*1024**2 and stem in {"vocals", "bass", "drums"} and
                0 <= level <= 100 and re.fullmatch("[0-9a-f]{64}", digest) and
                ((start == end == 0) or (0 <= start < end and end-start <= 30000))):
            raise ValueError()
    except (AttributeError, ValueError, TypeError):
        return handler.reply(400, "Parámetros de separación no válidos.")
    if not slot.acquire(blocking=False):
        return handler.reply(409, "La PC está procesando otra pista.")
    try:
        with tempfile.TemporaryDirectory(dir=work) as temp:
            source, target = Path(temp)/"source", Path(temp)/"mix.wav"
            checksum = hashlib.sha256()
            with source.open("wb") as out:
                remaining = size
                while remaining:
                    data = handler.rfile.read(min(65536, remaining))
                    if not data:
                        return
                    out.write(data)
                    checksum.update(data)
                    remaining -= len(data)
            if checksum.hexdigest() != digest:
                return handler.reply(400, "El archivo cambió durante el envío.")
            argv = [str(python), str(root/"tools/separate_audio.py"), str(source), str(target),
                    digest, stem, str(level), str(start), str(end)]
            env = os.environ.copy()
            env.pop("PYTHONPATH", None)
            process = subprocess.Popen(argv, env=env)
            deadline = time.monotonic()+1800
            try:
                while process.poll() is None:
                    if select.select([handler.connection], [], [], 1)[0] and not handler.connection.recv(1,socket.MSG_PEEK):
                        return
                    if time.monotonic() > deadline:
                        return handler.reply(504, "Tiempo de procesamiento agotado.")
            finally:
                if process.poll() is None:
                    process.kill()
                process.wait()
            if process.returncode:
                return handler.reply(422, "No se pudo separar la pista. Consulta la ventana de la PC.")
            handler.send_response(200)
            handler.send_header("Content-Type", "audio/wav")
            handler.send_header("Content-Length", str(target.stat().st_size))
            handler.end_headers()
            with target.open("rb") as audio:
                shutil.copyfileobj(audio, handler.wfile, 65536)
    except (ConnectionError, TimeoutError):
        return
    finally:
        slot.release()
