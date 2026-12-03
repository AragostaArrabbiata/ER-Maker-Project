#!/bin/sh
# Crea dist/ER-Maker-Linux.zip: app Linux con runtime Java incluso + file di disinstallazione.
# Va eseguito SU LINUX (il runtime Java e JavaFX sono quelli della piattaforma su cui si costruisce).
# gli script stanno in scripts/: si lavora dalla cartella principale del progetto (dove ci sono tools/, packaging/, build/, dist/)
cd "$(dirname "$0")/.." || exit 1
echo "=============================================="
echo "  ER-Maker - Creazione dist/ER-Maker-Linux.zip"
echo "=============================================="
[ "$(uname -s)" = "Linux" ] || { echo "[ERRORE] Questo script funziona solo su Linux."; exit 1; }
echo; echo "[1/3] Controllo JDK..."
sh tools/check-jdk.sh || exit 1
command -v jpackage >/dev/null 2>&1 || { echo "[ERRORE] jpackage non trovato: serve il JDK completo, non il solo JRE."; exit 1; }
command -v objcopy >/dev/null 2>&1 || echo "[AVVISO] 'objcopy' non trovato: se la build fallisce installa binutils (sudo apt install binutils)."
command -v zip >/dev/null 2>&1 || { echo "[ERRORE] Serve zip (sudo apt install zip)."; exit 1; }

echo; echo "[2/3] Compilo l'applicazione e creo l'immagine con runtime Java incluso (la prima volta scarica JavaFX: serve internet)..."
. tools/ensure-gradle.sh || exit 1
"$GRADLE" --no-daemon clean jpackageImage || { echo "[ERRORE] Build non riuscita: leggi i messaggi qui sopra."; exit 1; }
APPIMG="build/jpackage/ER-Maker"
[ -x "$APPIMG/bin/ER-Maker" ] || { echo "[ERRORE] $APPIMG/bin/ER-Maker non e' stato creato."; exit 1; }

echo; echo "[3/3] Creo lo zip..."
mkdir -p dist
sh packaging/make-zip.sh linux "$APPIMG" dist/ER-Maker-Linux.zip || exit 1
echo; echo "[FATTO] dist/ER-Maker-Linux.zip  (costruito per processori $(uname -m))"
echo "Dentro c'e' la cartella ER-Maker con bin/ER-Maker e Disinstalla-ER-Maker.sh."
