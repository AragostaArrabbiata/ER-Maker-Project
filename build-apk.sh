#!/bin/sh
# Crea l'app Android:  dist/ER-Maker.apk  (copiata anche in web/downloads/ER-Maker.apk)
# Richiede: JDK 17+, Android SDK (piattaforma 34 + build-tools) e internet alla prima build.
cd "$(dirname "$0")" || exit 1
echo "=============================================="
echo "  ER-Maker - Creazione app Android (.apk)"
echo "=============================================="
sh tools/check-jdk.sh || exit 1

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$SDK" ]; then
    for d in "$HOME/Android/Sdk" "$HOME/Library/Android/sdk"; do [ -d "$d" ] && SDK="$d" && break; done
fi
if [ -n "$SDK" ]; then
    echo "sdk.dir=$SDK" > android/local.properties
elif [ ! -f android/local.properties ]; then
    echo "[ERRORE] Android SDK non trovato."
    echo "  1) Installa Android Studio (https://developer.android.com/studio) e apri una volta SDK Manager"
    echo "     (servono 'Android SDK Platform 34' e 'Build-Tools'), oppure gli 'command line tools'."
    echo "  2) Poi imposta ANDROID_HOME, es.:  export ANDROID_HOME=\$HOME/Android/Sdk   e rilancia questo script."
    echo "  Alternativa senza SDK: pubblica la cartella web/ su un sito HTTPS e genera l'apk con https://www.pwabuilder.com"
    exit 1
fi

. tools/ensure-gradle.sh || exit 1
(cd android && "$GRADLE" --no-daemon assembleDebug) || { echo "[ERRORE] Build non riuscita: leggi i messaggi qui sopra."; exit 1; }
APK="android/app/build/outputs/apk/debug/app-debug.apk"
[ -f "$APK" ] || { echo "[ERRORE] $APK non trovato."; exit 1; }
mkdir -p dist web/downloads
cp "$APK" dist/ER-Maker.apk
cp "$APK" web/downloads/ER-Maker.apk
echo; echo "[FATTO] dist/ER-Maker.apk (copiato anche in web/downloads/)"
echo "Installa sul telefono/tablet: copia il file e aprilo (consenti 'installa app sconosciute')"
echo "oppure con USB:  adb install -r dist/ER-Maker.apk"
