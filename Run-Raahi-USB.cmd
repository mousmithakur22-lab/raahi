@echo off
setlocal
cd /d "%~dp0"
set "ADB=%CD%\.gradle\sdk\platform-tools\adb.exe"
if not exist "%ADB%" set "ADB=%ANDROID_HOME%\platform-tools\adb.exe"
if not exist "%ADB%" (echo Android platform tools missing. & pause & exit /b 1)
node -e "fetch('http://127.0.0.1:5180/navigation.js').then(r=>r.text()).then(t=>process.exit(t.includes('function shortestPath')?0:1)).catch(()=>process.exit(1))"
if errorlevel 1 (echo Run Start-Raahi first. & pause & exit /b 1)
"%ADB%" get-state || (echo Connect one phone and authorize USB debugging. & pause & exit /b 1)
"%ADB%" reverse tcp:5180 tcp:5180 || (pause & exit /b 1)
"%ADB%" install -r "build\local\Raahi-Local.apk" || (pause & exit /b 1)
"%ADB%" shell am start -n in.raahi.localdemo/.Campus
pause
