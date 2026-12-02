@echo off
cd /d D:\agent\HonorFlash-Optimizer
echo Building HonorFlashOptimizer APK...
call gradlew.bat clean assembleRelease
if %errorlevel% neq 0 (
    echo Build failed!
    pause
    exit /b 1
)
echo.
echo Build successful!
echo APK location: app\build\outputs\apk\release\app-release.apk
pause