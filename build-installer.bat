@echo off
setlocal EnableExtensions
cd /d "%~dp0"
title ER-Maker - Creazione installer Windows
set "APPVER=3.0.0"
set "PF86=%ProgramFiles(x86)%"

echo ==============================================
echo   ER-Maker %APPVER% - Creazione pacchetto Windows
echo ==============================================
echo.

echo [1/3] Controllo JDK...
call tools\check-jdk.bat || goto fail
where jpackage >nul 2>nul
if errorlevel 1 (
    echo [ERRORE] jpackage non trovato: il JDK installato e' incompleto o e' solo un JRE.
    goto fail
)

echo.
echo [2/3] Compilo l'applicazione e creo ER-Maker.exe ^(la prima volta scarica JavaFX: serve internet^)...
call tools\ensure-gradle.bat || goto fail
call "%GRADLE%" --no-daemon clean jpackageImage
if errorlevel 1 goto fail
if not exist "build\jpackage\ER-Maker\ER-Maker.exe" (
    echo [ERRORE] ER-Maker.exe non e' stato creato. Guarda gli errori qui sopra.
    goto fail
)
echo [OK] Applicazione portabile pronta: build\jpackage\ER-Maker\ER-Maker.exe

echo.
echo [3/3] Creo l'installer con procedura guidata e disinstallatore...
if not exist dist mkdir dist
set "ISCC="
if exist "%PF86%\Inno Setup 6\ISCC.exe" set "ISCC=%PF86%\Inno Setup 6\ISCC.exe"
if not defined ISCC if exist "%ProgramFiles%\Inno Setup 6\ISCC.exe" set "ISCC=%ProgramFiles%\Inno Setup 6\ISCC.exe"
if not defined ISCC if exist "%LOCALAPPDATA%\Programs\Inno Setup 6\ISCC.exe" set "ISCC=%LOCALAPPDATA%\Programs\Inno Setup 6\ISCC.exe"
if not defined ISCC for /f "delims=" %%i in ('where iscc 2^>nul') do if not defined ISCC set "ISCC=%%i"

if defined ISCC (
    "%ISCC%" /Qp "/DAppVersion=%APPVER%" "packaging\ER-Maker.iss"
    if errorlevel 1 goto fail
    echo.
    echo [FATTO] Installer: dist\ER-Maker-Setup-%APPVER%.exe
    goto done
)

where candle >nul 2>nul
if not errorlevel 1 (
    echo Inno Setup non trovato: uso WiX con jpackage.
    call "%GRADLE%" --no-daemon jpackage
    if errorlevel 1 goto fail
    copy /y "build\jpackage\*.exe" "dist\" >nul
    echo.
    echo [FATTO] Installer nella cartella dist
    goto done
)

echo.
echo [ATTENZIONE] Per creare l'installer serve UNO di questi strumenti gratuiti:
echo    - Inno Setup 6 ^(consigliato^): https://jrsoftware.org/isdl.php
echo    - WiX Toolset 3.x           : https://github.com/wixtoolset/wix3/releases
echo Installane uno e rilancia questo script. Nel frattempo l'app funziona gia' da
echo    build\jpackage\ER-Maker\ER-Maker.exe
goto done

:done
echo.
pause
exit /b 0

:fail
echo.
echo Operazione non riuscita. Leggi i messaggi qui sopra ^(vedi README.md, sezione Problemi comuni^).
pause
exit /b 1
