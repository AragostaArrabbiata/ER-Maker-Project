@echo off
setlocal enabledelayedexpansion
cd /d "%~dp0"
title ER-Maker - Creazione app Android (.apk)
echo ==============================================
echo   ER-Maker - Creazione app Android (.apk)
echo ==============================================
call tools\check-jdk.bat || goto fail

set "SDK=%ANDROID_HOME%"
if "%SDK%"=="" set "SDK=%ANDROID_SDK_ROOT%"
if "%SDK%"=="" if exist "%LOCALAPPDATA%\Android\Sdk" set "SDK=%LOCALAPPDATA%\Android\Sdk"
if not "!SDK!"=="" (
    set "SDKP=!SDK:\=/!"
    >android\local.properties echo sdk.dir=!SDKP!
) else if not exist android\local.properties (
    echo [ERRORE] Android SDK non trovato.
    echo   1^) Installa Android Studio ^(https://developer.android.com/studio^) e apri una volta SDK Manager
    echo      ^(servono "Android SDK Platform 34" e "Build-Tools"^).
    echo   2^) Imposta la variabile ANDROID_HOME ^(di solito %%LOCALAPPDATA%%\Android\Sdk^) e rilancia.
    echo   Alternativa senza SDK: pubblica la cartella web su un sito HTTPS e genera l'apk con https://www.pwabuilder.com
    goto fail
)

call tools\ensure-gradle.bat || goto fail
pushd android
call "%GRADLE%" --no-daemon assembleDebug
if errorlevel 1 ( popd & goto fail )
popd
set "APK=android\app\build\outputs\apk\debug\app-debug.apk"
if not exist "%APK%" ( echo [ERRORE] %APK% non trovato. & goto fail )
if not exist dist mkdir dist
if not exist web\downloads mkdir web\downloads
copy /y "%APK%" dist\ER-Maker.apk >nul
copy /y "%APK%" web\downloads\ER-Maker.apk >nul
echo.
echo [FATTO] dist\ER-Maker.apk ^(copiato anche in web\downloads^)
echo Installa su telefono/tablet: copia il file e aprilo ^(consenti "installa app sconosciute"^)
echo oppure con USB:  adb install -r dist\ER-Maker.apk
pause
exit /b 0
:fail
echo.
echo Operazione non riuscita. Leggi i messaggi qui sopra.
pause
exit /b 1
