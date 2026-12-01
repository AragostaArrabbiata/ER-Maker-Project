@echo off
setlocal EnableExtensions
rem gli script stanno in scripts\: si lavora dalla cartella principale del progetto (dove ci sono tools\, packaging\, build\, dist\)
cd /d "%~dp0.."
title ER-Maker - Creazione zip Windows
echo ==============================================
echo   ER-Maker - Creazione dist\ER-Maker-Windows.zip
echo ==============================================
echo.
echo [1/3] Controllo JDK...
call tools\check-jdk.bat || goto fail

echo.
echo [2/3] Compilo l'applicazione e creo ER-Maker.exe ^(la prima volta scarica JavaFX: serve internet^)...
call tools\ensure-gradle.bat || goto fail
call "%GRADLE%" --no-daemon clean jpackageImage
if errorlevel 1 goto fail
if not exist "build\jpackage\ER-Maker\ER-Maker.exe" ( echo [ERRORE] ER-Maker.exe non e' stato creato. & goto fail )

echo.
echo [3/3] Creo lo zip con l'app e il file di disinstallazione...
set "STAGE=build\zipstage"
if exist "%STAGE%" rmdir /s /q "%STAGE%"
mkdir "%STAGE%\ER-Maker"
xcopy "build\jpackage\ER-Maker" "%STAGE%\ER-Maker" /e /i /q /y /h >nul
if errorlevel 1 goto fail
copy /y "packaging\windows\Disinstalla-ER-Maker.bat" "%STAGE%\ER-Maker\" >nul
copy /y "packaging\windows\LEGGIMI.txt" "%STAGE%\ER-Maker\" >nul
if not exist dist mkdir dist
if exist "dist\ER-Maker-Windows.zip" del "dist\ER-Maker-Windows.zip"
tar -a -c -f "dist\ER-Maker-Windows.zip" -C "%STAGE%" ER-Maker 2>nul
if not exist "dist\ER-Maker-Windows.zip" powershell -NoProfile -ExecutionPolicy Bypass -Command "Compress-Archive -Path '%STAGE%\ER-Maker' -DestinationPath 'dist\ER-Maker-Windows.zip' -Force"
if not exist "dist\ER-Maker-Windows.zip" goto fail
rmdir /s /q "%STAGE%"
echo.
echo [FATTO] dist\ER-Maker-Windows.zip
echo Dentro c'e' la cartella ER-Maker con ER-Maker.exe e Disinstalla-ER-Maker.bat.
echo.
pause
exit /b 0

:fail
echo.
echo Operazione non riuscita. Leggi i messaggi qui sopra ^(vedi README.md, sezione Problemi comuni^).
pause
exit /b 1
