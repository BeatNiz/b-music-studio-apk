@echo off
setlocal
cd /d "%~dp0.."
if not exist ".build" mkdir ".build"
set "TMP=%CD%\.build"
set "TEMP=%TMP%"
set "PYTHONPATH=%CD%\.build\youtube-pc"
where node >nul 2>&1 || (echo Se necesita Node.js 22 o superior. & pause & exit /b 1)
python -c "import yt_dlp, yt_dlp_ejs, imageio_ffmpeg" >nul 2>&1
if errorlevel 1 (
  python -m pip install --disable-pip-version-check --no-cache-dir --target "%PYTHONPATH%" "yt-dlp[default]" imageio-ffmpeg
  if errorlevel 1 (pause & exit /b 1)
)
python -u tools\youtube_pc.py
if errorlevel 1 pause
