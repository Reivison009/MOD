@echo off
echo ========================================
echo  BaseFinder 1.0.0 - Minecraft 1.21.5
echo ========================================
echo.
where java >nul 2>&1
if %ERRORLEVEL% neq 0 (
    echo ERROR: Java 21+ required in PATH.
    pause
    exit /b 1
)
echo Building... (first run downloads Minecraft + dependencies)
call gradlew.bat clean build --no-daemon
if %ERRORLEVEL% neq 0 (
    echo.
    echo BUILD FAILED - see errors above.
    pause
    exit /b 1
)
echo.
echo ========================================
echo  BUILD SUCCESSFUL
echo ========================================
echo.
echo JAR: build\libs\BaseFinder-1.0.0.jar
echo Place it in your Minecraft 1.21.5 mods folder.
echo Toggle key in-game: B
echo.
pause
