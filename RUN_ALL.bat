@echo off
setlocal
cd /d "%~dp0"
call build.bat
if errorlevel 1 exit /b 1
java -jar build\flask-jinja-compiler.jar
if errorlevel 1 exit /b 1
call RUN_GENERATED_APP.bat
endlocal
