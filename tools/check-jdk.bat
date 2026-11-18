@echo off
rem Verifica che sia installato un JDK (non solo il JRE) versione 17 o superiore.
where javac >nul 2>nul
if errorlevel 1 (
    echo [ERRORE] Non trovo il JDK ^(comando javac^).
    echo          Installa un JDK 21 ^(es. Eclipse Temurin: https://adoptium.net^) e riapri il terminale.
    echo          Se e' gia' installato, imposta JAVA_HOME e aggiungi %%JAVA_HOME%%\bin al PATH.
    exit /b 1
)
set "JV="
for /f "tokens=2" %%v in ('javac -version 2^>^&1') do set "JV=%%v"
for /f "delims=." %%m in ("%JV%") do set "JMAJOR=%%m"
if "%JMAJOR%"=="" set "JMAJOR=0"
if %JMAJOR% LSS 17 (
    echo [ERRORE] Trovato JDK %JV%: serve la versione 17 o superiore ^(consigliata 21^).
    exit /b 1
)
echo [OK] JDK %JV%
exit /b 0
