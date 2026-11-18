@echo off
setlocal
cd /d "%~dp0"
title ER-Maker - Avvio in modalita sviluppo
call tools\check-jdk.bat || goto fail
call tools\ensure-gradle.bat || goto fail
call "%GRADLE%" run
if errorlevel 1 goto fail
exit /b 0
:fail
echo.
echo Operazione non riuscita. Leggi i messaggi qui sopra.
pause
exit /b 1
