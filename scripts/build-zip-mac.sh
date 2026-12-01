#!/bin/sh
# Crea dist/ER-Maker-macOS.zip: ER-Maker.app con runtime Java incluso + file di disinstallazione.
# Va eseguito SU UN MAC (Intel e Apple Silicon vanno costruiti ciascuno sul proprio tipo di Mac).
# gli script stanno in scripts/: si lavora dalla cartella principale del progetto (dove ci sono tools/, packaging/, build/, dist/)
cd "$(dirname "$0")/.." || exit 1
echo "=============================================="
echo "  ER-Maker - Creazione dist/ER-Maker-macOS.zip"
echo "=============================================="
[ "$(uname -s)" = "Darwin" ] || { echo "[ERRORE] Questo script funziona solo su macOS."; exit 1; }
echo; echo "[1/4] Controllo JDK..."
sh tools/check-jdk.sh || exit 1
command -v jpackage >/dev/null 2>&1 || { echo "[ERRORE] jpackage non trovato: serve il JDK completo."; exit 1; }

echo; echo "[2/4] Icona (.icns)..."
ICNS="packaging/er-maker.icns"
if [ ! -f "$ICNS" ]; then
    SRC="src/main/resources/icons/er-maker.png"
    SET="build/er-maker.iconset"; rm -rf "$SET"; mkdir -p "$SET"
    for s in 16 32 64 128 256; do sips -z $s $s "$SRC" --out "$SET/tmp_$s.png" >/dev/null || exit 1; done
    cp "$SET/tmp_16.png"  "$SET/icon_16x16.png";    cp "$SET/tmp_32.png"  "$SET/icon_16x16@2x.png"
    cp "$SET/tmp_32.png"  "$SET/icon_32x32.png";    cp "$SET/tmp_64.png"  "$SET/icon_32x32@2x.png"
    cp "$SET/tmp_128.png" "$SET/icon_128x128.png";  cp "$SET/tmp_256.png" "$SET/icon_128x128@2x.png"
    cp "$SET/tmp_256.png" "$SET/icon_256x256.png"
    rm -f "$SET"/tmp_*.png
    iconutil -c icns "$SET" -o "$ICNS" || { echo "[AVVISO] Icona non creata: si usa quella predefinita."; rm -f "$ICNS"; }
fi

echo; echo "[3/4] Compilo l'applicazione e creo ER-Maker.app (la prima volta scarica JavaFX: serve internet)..."
. tools/ensure-gradle.sh || exit 1
"$GRADLE" --no-daemon clean jpackageImage || { echo "[ERRORE] Build non riuscita: leggi i messaggi qui sopra."; exit 1; }
APP="build/jpackage/ER-Maker.app"
[ -d "$APP" ] || { echo "[ERRORE] $APP non e' stato creato."; exit 1; }

echo; echo "[3b/4] Firma ad-hoc dell'app (obbligatoria sui Mac Apple Silicon: senza firma macOS la termina)..."
# La firma "ad-hoc" e' gratuita (non serve un account Apple Developer): non toglie l'avviso di Gatekeeper al primo
# avvio, ma fa si' che il codice arm64 venga eseguito. Si firma dopo aver tolto gli attributi estesi.
xattr -cr "$APP" 2>/dev/null || true
if codesign --force --deep --sign - "$APP" && codesign --verify --deep --strict "$APP"; then
    echo "[OK] Firma ad-hoc verificata."
else
    echo "[AVVISO] Firma ad-hoc non riuscita: su Apple Silicon l'app potrebbe non avviarsi."
fi

echo; echo "[4/4] Creo lo zip..."
mkdir -p dist
sh packaging/make-zip.sh macos "$APP" dist/ER-Maker-macOS.zip || exit 1
echo; echo "[FATTO] dist/ER-Maker-macOS.zip  (costruito per processori $(uname -m))"
echo "Dentro c'e' la cartella ER-Maker con ER-Maker.app e 'Disinstalla ER-Maker.command'."
echo "Primo avvio: l'app non e' notarizzata da Apple (vedi LEGGIMI.txt dentro lo zip)."
