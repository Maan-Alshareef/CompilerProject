@echo off
setlocal EnableExtensions
chcp 65001 >nul
cd /d "%~dp0"

if not exist output\app.py (
    echo Generated application not found. Running compiler first...
    call build.bat
    if errorlevel 1 exit /b 1
    java -jar build\flask-jinja-compiler.jar
    if errorlevel 1 exit /b 1
)

if not exist .venv\Scripts\python.exe (
    where py >nul 2>nul
    if not errorlevel 1 (
        py -3 -m venv .venv
    ) else (
        python -m venv .venv
    )
    if errorlevel 1 (
        echo Python 3 was not found. Install Python 3.10 or newer.
        exit /b 1
    )
)

.venv\Scripts\python.exe -m pip install -r output\requirements.txt
if errorlevel 1 exit /b 1
cd output
..\.venv\Scripts\python.exe app.py
endlocal
