@echo off
setlocal

set "DEVICE=%~1"
if "%DEVICE%"=="" set "DEVICE=10.30.12.134:5555"

set "APK=%~dp0app\build\outputs\apk\release\Sanbot ADBD Starter-1.0.001-release.apk"
set "PACKAGE=com.fbcti.sanbot.adbdstarter"
set "ACTIVITY=com.fbcti.sanbot.adbdstarter/.MainActivity"

if not exist "%APK%" (
    echo APK not found: "%APK%"
    echo Build it first with: gradlew.bat app:assembleRelease
    exit /b 1
)

echo Connecting to %DEVICE%...
adb connect %DEVICE%
if errorlevel 1 exit /b 1

echo Installing "%APK%"...
set "INSTALL_LOG=%TEMP%\sanbot-adbdstarter-install.log"
adb -s %DEVICE% install -r "%APK%" > "%INSTALL_LOG%" 2>&1
type "%INSTALL_LOG%"
findstr /C:"Success" "%INSTALL_LOG%" >nul
if errorlevel 1 (
    echo Install failed; not starting %PACKAGE%.
    exit /b 1
)

echo Starting %PACKAGE%...
adb -s %DEVICE% shell am start -n %ACTIVITY%
if errorlevel 1 exit /b 1

echo Done.
endlocal
