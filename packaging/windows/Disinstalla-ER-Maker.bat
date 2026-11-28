@echo off
setlocal EnableExtensions
rem ===========================================================================
rem  ER-Maker - disinstallazione (versione zip portabile, Windows)
rem  Doppio click: mostra cosa verra' eliminato, chiede UNA conferma e poi cancella
rem    - la cartella intera del programma (quella che contiene questo file)
rem    - %APPDATA%\ER-Maker            impostazioni, salvataggi automatici, log
rem    - Documenti\ER-Maker            progetti ed esportazioni (NON recuperabili)
rem  Senza conferma:  Disinstalla-ER-Maker.bat /yes
rem ===========================================================================

if defined ERM_FASE2 goto run

rem ---- fase 1: controlli e passaggio a una copia temporanea ------------------
rem Un .bat non puo' cancellare la cartella in cui sta girando: si rilancia da una copia in TEMP.
rem La cartella e il si arrivano alla copia con variabili d'ambiente: il comando start con piu' argomenti
rem tra virgolette sbaglia il nome del file e dava l'errore sulla sintassi del nome del file.
set "APPDIR="
for %%I in ("%~dp0.") do set "APPDIR=%%~fI"
set "YES=0"
if /i "%~1"=="/yes" set "YES=1"
if /i "%~1"=="-y" set "YES=1"
if /i "%~1"=="--yes" set "YES=1"

call :checkdir "%APPDIR%" || goto notfound

rem cartella temporanea in forma corta 8.3: senza spazi o simboli anche se il nome utente li ha
set "TMPDIR=%TEMP%"
for %%I in ("%TEMP%") do set "TMPDIR=%%~sI"
set "TMPBAT=%TMPDIR%\ER-Maker-disinstalla-%RANDOM%%RANDOM%.bat"
copy /y "%~f0" "%TMPBAT%" >nul 2>nul
if not exist "%TMPBAT%" goto notfound2

set "ERM_FASE2=1"
set "ERM_APPDIR=%APPDIR%"
set "ERM_YES=%YES%"
cd /d "%TMPDIR%"
start "Disinstalla ER-Maker" "%TMPBAT%"
exit /b 0

:notfound
echo.
echo [ERRORE] Questo file deve stare nella cartella di ER-Maker, accanto a ER-Maker.exe.
echo          Cartella controllata: %APPDIR%
echo          Per sicurezza non cancello nulla.
echo.
pause
exit /b 1

:notfound2
echo.
echo [ERRORE] Non riesco a creare un file temporaneo in %TEMP%.
echo.
pause
exit /b 1

rem ---- controllo che la cartella sia davvero quella di ER-Maker --------------
:checkdir
set "CHK=%~1"
if "%CHK%"=="" exit /b 1
if not exist "%CHK%\ER-Maker.exe" exit /b 1
if not exist "%CHK%\app\ER-Maker.cfg" exit /b 1
if not exist "%CHK%\runtime\release" exit /b 1
set "LEAF="
for %%I in ("%CHK%") do set "LEAF=%%~nxI"
if "%LEAF%"=="" exit /b 1
for %%N in (Desktop Documents Downloads Scrivania Documenti) do if /i "%LEAF%"=="%%N" exit /b 1
exit /b 0

rem ---- fase 2: siamo la copia temporanea in %TEMP% ----------------------------
:run
set "APPDIR=%ERM_APPDIR%"
set "YES=%ERM_YES%"
title Disinstalla ER-Maker
cd /d "%TEMP%"
call :checkdir "%APPDIR%" || goto bad

rem cartella che contiene quella del programma, es. ER-Maker-Windows creata da Estrai tutto: si toglie solo se resta vuota
set "PARENT="
set "PLEAF="
for %%I in ("%APPDIR%\..") do set "PARENT=%%~fI"
for %%I in ("%PARENT%") do set "PLEAF=%%~nxI"

set "DOCS1=%USERPROFILE%\Documents\ER-Maker"
set "DOCS2="
for /f "usebackq delims=" %%D in (`powershell -NoProfile -Command "[Environment]::GetFolderPath('MyDocuments')" 2^>nul`) do set "DOCS2=%%D\ER-Maker"
if /i "%DOCS2%"=="%DOCS1%" set "DOCS2="

echo ==============================================
echo   ER-Maker - Disinstallazione
echo ==============================================
echo.
echo Verranno eliminati:
echo   - programma:     %APPDIR%
echo   - impostazioni:  %APPDATA%\ER-Maker
echo   - progetti:      %DOCS1%   (NON recuperabili)
if not "%DOCS2%"=="" echo   - progetti:      %DOCS2%   (NON recuperabili)
echo.

if "%YES%"=="1" goto go
set "ANS=N"
set /p "ANS=Vuoi continuare? [S/N, invio = N] "
set "ANS=%ANS:~0,1%"
if /i "%ANS%"=="S" goto go
if /i "%ANS%"=="Y" goto go
goto cancel

:go
echo.
taskkill /f /im ER-Maker.exe >nul 2>nul
timeout /t 2 /nobreak >nul 2>nul

call :deldir "%APPDATA%\ER-Maker"
call :deldir "%LOCALAPPDATA%\ER-Maker"
call :deldir "%DOCS1%"
if not "%DOCS2%"=="" call :deldir "%DOCS2%"

rem la cartella del programma per ultima (qualche tentativo se un file e' ancora in uso)
set "TRIES=0"
:retry
if exist "%APPDIR%" rmdir /s /q "%APPDIR%" 2>nul
if not exist "%APPDIR%" goto appgone
set /a TRIES+=1
if %TRIES% GEQ 5 goto appfail
timeout /t 2 /nobreak >nul 2>nul
goto retry

:appgone
echo   eliminato: %APPDIR%
call :delparent
echo.
echo Disinstallazione completata.
goto finish

:appfail
echo   NON eliminato: %APPDIR%
echo.
echo Alcuni file sono ancora in uso. Chiudi ER-Maker e le finestre di Esplora risorse
echo aperte su quella cartella, poi elimina a mano la cartella rimasta.
goto finish

:cancel
echo.
echo Annullato: non e' stato cancellato nulla.
goto finish

:bad
echo.
echo [ERRORE] La cartella "%APPDIR%" non sembra quella di ER-Maker. Non cancello nulla.
goto finish

:finish
echo.
if not "%YES%"=="1" pause
rem la copia temporanea si elimina da sola
(goto) 2>nul & del "%~f0"

:delparent
if "%PLEAF%"=="" goto :eof
if /i not "%PLEAF:~0,8%"=="ER-Maker" goto :eof
if not exist "%PARENT%" goto :eof
rmdir "%PARENT%" 2>nul
if not exist "%PARENT%" echo   eliminato: %PARENT%
goto :eof

:deldir
if not exist "%~1" goto :eof
rmdir /s /q "%~1" 2>nul
if exist "%~1" echo   NON eliminato: %~1
if not exist "%~1" echo   eliminato: %~1
goto :eof
