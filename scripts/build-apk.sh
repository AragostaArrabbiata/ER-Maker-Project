#!/bin/sh
# Crea l'app Android:  dist/ER-Maker.apk   (firmata)
# Richiede: JDK 17+, Android SDK (piattaforma 34 + build-tools) e internet alla prima build.
#
# FIRMA. Android aggiorna un'app solo se il nuovo .apk e' firmato con la STESSA chiave di quello gia' installato.
# Per questo le release devono essere firmate sempre con la stessa chiave (vedi docs/AGGIORNAMENTI.md, "Chiave di firma").
# Variabili (le imposta il workflow dai Secrets del repository):
#   ERM_KEYSTORE_FILE      percorso del file .jks / .keystore
#   ERM_KEYSTORE_PASSWORD  password del keystore
#   ERM_KEY_ALIAS          nome della chiave
#   ERM_KEY_PASSWORD       password della chiave (se manca si usa quella del keystore)
#   ERM_REQUIRE_RELEASE_SIGNING=true   fallisce se manca la chiave (usato dal workflow per i tag)
# Senza chiave (build in locale) l'.apk e' firmato con la chiave di debug: va bene per provarlo ma NON si aggiorna
# con le versioni costruite da GitHub.
# La versione (versionName/versionCode) viene da ERM_VERSION (tag della Release) oppure da gradle.properties.
cd "$(dirname "$0")/.." || exit 1
echo "=============================================="
echo "  ER-Maker - Creazione app Android (.apk)"
echo "=============================================="
sh tools/check-jdk.sh || exit 1

if [ -z "${ERM_KEYSTORE_FILE:-}" ]; then
    if [ "${ERM_REQUIRE_RELEASE_SIGNING:-}" = "true" ]; then
        echo "[ERRORE] Manca la chiave di firma dell'app Android (secret ANDROID_KEYSTORE_BASE64)."
        echo "  Senza la stessa chiave a ogni versione Android rifiuta gli aggiornamenti: la release e' stata fermata."
        echo "  Come crearla e salvarla: docs/AGGIORNAMENTI.md, sezione \"Chiave di firma Android\"."
        exit 1
    fi
    echo "[AVVISO] Nessuna chiave di release: l'apk viene firmato con la chiave di debug (solo per prove)."
elif [ ! -f "$ERM_KEYSTORE_FILE" ]; then
    echo "[ERRORE] File della chiave non trovato: $ERM_KEYSTORE_FILE"
    exit 1
fi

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
    exit 1
fi

. tools/ensure-gradle.sh || exit 1
(cd android && "$GRADLE" --no-daemon assembleRelease) || { echo "[ERRORE] Build non riuscita: leggi i messaggi qui sopra."; exit 1; }
APK="android/app/build/outputs/apk/release/app-release.apk"
[ -f "$APK" ] || { echo "[ERRORE] $APK non trovato (se la firma non e' configurata Gradle produce app-release-unsigned.apk)."; ls android/app/build/outputs/apk/release 2>/dev/null; exit 1; }
mkdir -p dist
cp "$APK" dist/ER-Maker.apk
echo; echo "[FATTO] dist/ER-Maker.apk"
echo "Installa sul telefono/tablet: copia il file e aprilo (consenti 'installa app sconosciute')"
echo "oppure con USB:  adb install -r dist/ER-Maker.apk"
