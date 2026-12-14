@echo off
setlocal EnableDelayedExpansion
cd /d "%~dp0"

where javac >nul 2>nul
if errorlevel 1 (
    echo [ERROR] javac was not found in PATH. Please install JDK 17 or higher.
    exit /b 1
)

if not exist "lib\mysql-connector-j.jar" (
    echo [ERROR] Missing lib\mysql-connector-j.jar.
    exit /b 1
)

if exist "out\production\Vyavastha" rmdir /s /q "out\production\Vyavastha"
mkdir "out\production\Vyavastha"

set "SRC_LIST=%TEMP%\vyavastha_sources_%RANDOM%_%RANDOM%.txt"
if exist "%SRC_LIST%" del "%SRC_LIST%"
for /r "src" %%f in (*.java) do (
    set "FILE_PATH=%%~ff"
    set "FILE_PATH=!FILE_PATH:\=/!"
    >> "%SRC_LIST%" echo "!FILE_PATH!"
)

if not exist "%SRC_LIST%" (
    echo [ERROR] No Java source files found under src\.
    exit /b 1
)

javac -encoding UTF-8 -cp "lib\mysql-connector-j.jar" -d "out\production\Vyavastha" @"%SRC_LIST%"
set "BUILD_EXIT=%ERRORLEVEL%"
del "%SRC_LIST%" 2>nul

if not "%BUILD_EXIT%"=="0" (
    echo [ERROR] Compilation failed.
    exit /b %BUILD_EXIT%
)

echo Build succeeded: out\production\Vyavastha
