@echo off
setlocal
cd /d "%~dp0"
if not exist .venv\Scripts\python.exe py -3 -m venv .venv
if errorlevel 1 exit /b 1
.venv\Scripts\python.exe -m pip install -r flask_app\requirements.txt
if errorlevel 1 exit /b 1
cd flask_app
..\.venv\Scripts\python.exe app.py
endlocal
