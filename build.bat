@echo off
setlocal EnableExtensions EnableDelayedExpansion
chcp 65001 >nul
cd /d "%~dp0"
set "ROOT=%CD%"
set "ANTLR_VERSION=4.13.2"
set "ANTLR_DIR=%ROOT%\.tools"
set "ANTLR_JAR=%ANTLR_DIR%\antlr-%ANTLR_VERSION%-complete.jar"
set "ANTLR_URL=https://www.antlr.org/download/antlr-%ANTLR_VERSION%-complete.jar"
set "GENERATED_DIR=%ROOT%\build\generated-src\antlr"

rem Never leave a compiler JAR from an older handwritten-parser build behind.
if exist build\flask-jinja-compiler.jar del /q build\flask-jinja-compiler.jar
if not exist "%ANTLR_DIR%" mkdir "%ANTLR_DIR%"
if not exist "%ANTLR_JAR%" (
    echo ANTLR %ANTLR_VERSION% not found; downloading the official complete JAR...
    powershell -NoProfile -ExecutionPolicy Bypass -Command "Invoke-WebRequest -UseBasicParsing -Uri '%ANTLR_URL%' -OutFile '%ANTLR_JAR%'"
    if errorlevel 1 (
        echo ERROR: Could not download ANTLR %ANTLR_VERSION%.
        exit /b 1
    )
)

if exist build\classes rmdir /s /q build\classes
if exist build\test-classes rmdir /s /q build\test-classes
if exist build\antlr-runtime rmdir /s /q build\antlr-runtime
if exist "%GENERATED_DIR%" rmdir /s /q "%GENERATED_DIR%"
if exist build\main-sources.txt del /q build\main-sources.txt
if exist build\test-sources.txt del /q build\test-sources.txt
if not exist build mkdir build
mkdir build\classes
mkdir build\test-classes
mkdir build\antlr-runtime
mkdir "%GENERATED_DIR%"

pushd src\main\antlr
java -jar "%ANTLR_JAR%" -Dlanguage=Java -visitor -no-listener -Xexact-output-dir -o "%GENERATED_DIR%" PythonLexer.g4 JinjaLexer.g4 HtmlLexer.g4 CssLexer.g4
if errorlevel 1 (popd & exit /b 1)
java -jar "%ANTLR_JAR%" -Dlanguage=Java -visitor -no-listener -Xexact-output-dir -lib "%GENERATED_DIR%" -o "%GENERATED_DIR%" PythonParser.g4 JinjaParser.g4 HtmlParser.g4 CssParser.g4
if errorlevel 1 (popd & exit /b 1)
popd

> build\main-sources.txt (
    for /r "src\main\java" %%F in (*.java) do (
        set "SOURCE_PATH=%%~fF"
        set "SOURCE_PATH=!SOURCE_PATH:\=/!"
        echo "!SOURCE_PATH!"
    )
    for /r "%GENERATED_DIR%" %%F in (*.java) do (
        set "SOURCE_PATH=%%~fF"
        set "SOURCE_PATH=!SOURCE_PATH:\=/!"
        echo "!SOURCE_PATH!"
    )
)
javac --release 17 -encoding UTF-8 -cp "%ANTLR_JAR%" -d build\classes @build\main-sources.txt
if errorlevel 1 exit /b 1

pushd build\antlr-runtime
jar xf "%ANTLR_JAR%"
if errorlevel 1 (popd & exit /b 1)
popd
jar --create --file build\flask-jinja-compiler.jar --main-class compiler.Main -C build\classes . -C build\antlr-runtime org/antlr/v4/runtime
if errorlevel 1 exit /b 1

> build\test-sources.txt (
    for /r "src\test\java" %%F in (*.java) do (
        set "SOURCE_PATH=%%~fF"
        set "SOURCE_PATH=!SOURCE_PATH:\=/!"
        echo "!SOURCE_PATH!"
    )
)
for %%A in (build\test-sources.txt) do if %%~zA GTR 0 (
    javac --release 17 -encoding UTF-8 -cp "build\classes;%ANTLR_JAR%" -d build\test-classes @build\test-sources.txt
    if errorlevel 1 exit /b 1
)

del /q build\main-sources.txt build\test-sources.txt >nul 2>nul
echo Build completed with ANTLR %ANTLR_VERSION%: build\flask-jinja-compiler.jar
endlocal
