@echo off
setlocal
cd /d "%~dp0"
where node >nul 2>&1 || (echo Install Node.js 26 to run Raahi. & pause & exit /b 1)
if not exist "web\node_modules\three\build\three.module.min.js" (
 call npm.cmd ci --prefix web --ignore-scripts --no-audit --no-fund
 if errorlevel 1 (pause & exit /b 1)
)
node -e "fetch('http://127.0.0.1:5180/navigation.js').then(r=>r.text()).then(t=>process.exit(t.includes('function shortestPath')?0:1)).catch(()=>process.exit(1))"
if not errorlevel 1 (
 start "" http://127.0.0.1:5180/
 exit /b 0
)
echo Opening Raahi at http://127.0.0.1:5180/ ... Keep this window open.
start "" /b node -e "const url='http://127.0.0.1:5180/'; async function openWhenReady(){for(let i=0;i<40;i++){try{const r=await fetch(url);if((await r.text()).includes('Raahi')){require('node:child_process').execFile('explorer.exe',[url]);return}}catch{}await new Promise(resolve=>setTimeout(resolve,500))}}openWhenReady()"
node web/server.cjs
if errorlevel 1 pause
