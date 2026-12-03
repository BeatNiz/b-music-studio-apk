@echo off
setlocal
cd /d "%~dp0.."
if not exist ".build" mkdir ".build"
set "TEMP=%CD%\.build"
set "TMP=%TEMP%"
set "PYTHONPATH="
set "WORKER=.build\ia-pc\Scripts\python.exe"
if not exist "%WORKER%" python -m venv .build\ia-pc
if errorlevel 1 goto fail
"%WORKER%" -c "import torch, torchaudio; assert torch.__version__.split('+')[0] == '2.8.0'" >nul 2>&1
if errorlevel 1 "%WORKER%" -m pip install --no-cache-dir --index-url https://download.pytorch.org/whl/cpu torch==2.8.0 torchaudio==2.8.0
if errorlevel 1 goto fail
"%WORKER%" -c "import numpy, imageio_ffmpeg" >nul 2>&1
if errorlevel 1 "%WORKER%" -m pip install --no-cache-dir numpy imageio-ffmpeg
if errorlevel 1 goto fail
set "PYTHONPATH=%CD%\.build\youtube-pc"
python -u tools\youtube_pc.py
if errorlevel 1 goto fail
exit /b 0
:fail
echo Revisa el mensaje anterior. Usa Python de 64 bits compatible con PyTorch 2.8.
pause
exit /b 1
