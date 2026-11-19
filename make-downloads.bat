@echo off
setlocal
cd /d "%~dp0"
rem Raccoglie gli installer gia' creati in dist\ nel file web\downloads\ER-Maker.zip (scaricabile dalla pagina web).
if not exist dist ( echo Cartella dist non trovata: esegui prima build-installer.bat ^(e gli altri build^). & pause & exit /b 1 )
if not exist web\downloads mkdir web\downloads
if exist web\downloads\ER-Maker.zip del web\downloads\ER-Maker.zip
powershell -NoProfile -ExecutionPolicy Bypass -Command "$f = Get-ChildItem -Path 'dist' -Exclude 'ER-Maker.apk'; if (-not $f) { exit 2 }; Compress-Archive -Path $f.FullName -DestinationPath 'web\downloads\ER-Maker.zip' -Force"
if errorlevel 1 ( echo Nessun file da inserire in dist\. & pause & exit /b 1 )
echo [FATTO] web\downloads\ER-Maker.zip
pause
