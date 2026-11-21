@echo off
setlocal EnableExtensions
cd /d "%~dp0"
title ER-Maker - Creazione zip Android
echo ==============================================
echo   ER-Maker - Creazione dist\ER-Maker-Android.zip
echo ==============================================
echo.
echo [1/2] Creo l'app Android ^(.apk^)...
call build-apk.bat
if errorlevel 1 goto fail
if not exist "dist\ER-Maker.apk" ( echo [ERRORE] dist\ER-Maker.apk non trovato. & goto fail )

echo.
echo [2/2] Creo lo zip...
set "STAGE=build\zipstage-android"
if exist "%STAGE%" rmdir /s /q "%STAGE%"
mkdir "%STAGE%\ER-Maker"
copy /y "dist\ER-Maker.apk" "%STAGE%\ER-Maker\" >nul
copy /y "packaging\android\LEGGIMI.txt" "%STAGE%\ER-Maker\" >nul
if exist "dist\ER-Maker-Android.zip" del "dist\ER-Maker-Android.zip"
tar -a -c -f "dist\ER-Maker-Android.zip" -C "%STAGE%" ER-Maker 2>nul
if not exist "dist\ER-Maker-Android.zip" powershell -NoProfile -ExecutionPolicy Bypass -Command "Compress-Archive -Path '%STAGE%\ER-Maker' -DestinationPath 'dist\ER-Maker-Android.zip' -Force"
if not exist "dist\ER-Maker-Android.zip" goto fail
rmdir /s /q "%STAGE%"
echo.
echo [FATTO] dist\ER-Maker-Android.zip
echo.
pause
exit /b 0

:fail
echo.
echo Operazione non riuscita. Leggi i messaggi qui sopra.
pause
exit /b 1
