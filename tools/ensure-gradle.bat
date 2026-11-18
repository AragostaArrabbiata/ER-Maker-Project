@echo off
rem Prepara Gradle 8.10.2 in .tools\ (scaricato una sola volta). Imposta la variabile GRADLE.
rem Richiede internet solo la prima volta.
set "GRADLE_VER=8.10.2"
set "GRADLE_HOME_LOCAL=%~dp0..\.tools\gradle-%GRADLE_VER%"
set "GRADLE="
if exist "%GRADLE_HOME_LOCAL%\bin\gradle.bat" goto have
echo.
echo [INFO] Scarico Gradle %GRADLE_VER% ^(una sola volta^)...
if not exist "%~dp0..\.tools" mkdir "%~dp0..\.tools"
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; [Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12; Invoke-WebRequest -UseBasicParsing 'https://services.gradle.org/distributions/gradle-%GRADLE_VER%-bin.zip' -OutFile '%~dp0..\.tools\gradle.zip'; Expand-Archive -Force '%~dp0..\.tools\gradle.zip' '%~dp0..\.tools'"
if errorlevel 1 (
    echo [ERRORE] Download di Gradle non riuscito. Controlla la connessione internet o il proxy.
    echo          In alternativa scarica Gradle %GRADLE_VER% da https://gradle.org/releases e
    echo          estrailo in .tools\gradle-%GRADLE_VER%
    exit /b 1
)
del "%~dp0..\.tools\gradle.zip" >nul 2>nul
:have
set "GRADLE=%GRADLE_HOME_LOCAL%\bin\gradle.bat"
exit /b 0
