@echo off
setlocal
cd /d "%~dp0"
rem Copia gli zip gia' creati in dist\ ^(Windows, Linux, macOS, macOS-AppleSilicon, Android^) in web\downloads\,
rem da dove li scarica il pulsante "Scarica app" della pagina web.
if not exist web\downloads mkdir web\downloads
set N=0
for %%O in (Windows Linux macOS macOS-AppleSilicon Android) do call :copyone %%O
if %N%==0 ( echo Nessuno zip in dist\: esegui prima i build-zip-* & pause & exit /b 1 )
echo [FATTO] %N zip su 4 copiati in web\downloads\
pause
exit /b 0

:copyone
if exist "dist\ER-Maker-%1.zip" (
    copy /y "dist\ER-Maker-%1.zip" "web\downloads\" >nul
    echo [OK]     web\downloads\ER-Maker-%1.zip
    set /a N+=1
) else (
    echo [MANCA]  dist\ER-Maker-%1.zip
)
goto :eof
