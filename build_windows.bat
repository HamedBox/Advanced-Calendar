@echo off
echo Running Hamed Note unit and Robolectric tests...
call gradlew.bat :app:testDebugUnitTest
if %ERRORLEVEL% NEQ 0 (
    echo Tests failed!
    exit /b %ERRORLEVEL%
)
echo Building Debug APK...
call gradlew.bat :app:assembleDebug
if %ERRORLEVEL% NEQ 0 (
    echo Build failed!
    exit /b %ERRORLEVEL%
)
echo Build complete: app\build\outputs\apk\debug\app-debug.apk
pause
