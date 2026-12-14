@echo off
setlocal
cd /d "%~dp0"

call "%~dp0build.bat"
if errorlevel 1 (
    echo.
    pause
    exit /b 1
)

where java >nul 2>nul
if errorlevel 1 (
    echo [ERROR] java was not found in PATH. Please install JDK 17 or higher.
    pause
    exit /b 1
)

if not exist "config.properties" (
    echo [WARNING] config.properties not found. Copy config.example.properties to config.properties and set your MySQL password.
)

echo Launching Vyavastha Swing GUI...
java -cp "out\production\Vyavastha;lib\mysql-connector-j.jar" Main
if errorlevel 1 (
    echo.
    echo [ERROR] Vyavastha exited with an error.
    pause
    exit /b 1
)
