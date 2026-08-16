@echo off
set /p RICKYY_URL=Enter your HTTPS server URL (example: https://your-service.onrender.com/):
if "%RICKYY_URL%"=="" (
  echo URL is required.
  pause
  exit /b 1
)
call gradlew.bat :app:assembleDebug -PRICKYY_SERVER_URL=%RICKYY_URL%
if errorlevel 1 (
  echo Build failed.
  pause
  exit /b 1
)
echo APK build complete. Check app\build\outputs\apk\debug\app-debug.apk
pause
