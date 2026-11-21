#!/bin/sh
# Crea dist/ER-Maker-Android.zip: ER-Maker.apk + istruzioni (su Android la disinstallazione la fa il sistema).
# Richiede: JDK 17+, Android SDK (piattaforma 34 + build-tools) e internet alla prima build (vedi build-apk.sh).
cd "$(dirname "$0")" || exit 1
echo "=============================================="
echo "  ER-Maker - Creazione dist/ER-Maker-Android.zip"
echo "=============================================="
command -v zip >/dev/null 2>&1 || { echo "[ERRORE] Serve zip (sudo apt install zip)."; exit 1; }
echo; echo "[1/2] Creo l'app Android (.apk)..."
sh build-apk.sh || exit 1
[ -f dist/ER-Maker.apk ] || { echo "[ERRORE] dist/ER-Maker.apk non trovato."; exit 1; }
echo; echo "[2/2] Creo lo zip..."
sh packaging/make-zip.sh android dist/ER-Maker.apk dist/ER-Maker-Android.zip || exit 1
echo; echo "[FATTO] dist/ER-Maker-Android.zip"
