@echo off
setlocal
cd /d "%~dp0"
echo Building native Sannidhi (Android SDK 35 and JDK 17 required).
call gradlew.bat :app:assembleDebug --no-daemon
if errorlevel 1 (
  echo Build failed. See the errors above.
  pause
  exit /b 1
)
echo APK: app\build\outputs\apk\debug\app-debug.apk
pause
