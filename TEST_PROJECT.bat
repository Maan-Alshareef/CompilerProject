@echo off
setlocal
cd /d "%~dp0"
call build.bat
if errorlevel 1 exit /b 1
java -cp "build\classes;build\test-classes;.tools\antlr-4.13.2-complete.jar" compiler.CompilerSmokeTest "%CD%"
if errorlevel 1 exit /b 1
pause
endlocal
