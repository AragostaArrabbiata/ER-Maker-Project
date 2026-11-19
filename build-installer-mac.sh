#!/bin/sh
# Crea l'installer macOS di ER-Maker:  dist/ER-Maker-<versione>.dmg  (+ .pkg con ERM_PKG=1)
# Va eseguito SU UN MAC (per Intel e Apple Silicon serve costruire su un Mac di ciascun tipo).
cd "$(dirname "$0")" || exit 1
APPVER="3.0.0"

echo "=============================================="
echo "  ER-Maker $APPVER - Creazione installer macOS"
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
echo "[OK] App pronta: $APP"

echo; echo "[4/4] Creo l'installer in dist/ ..."
mkdir -p dist
jpackage --type dmg --app-image "$APP" --name ER-Maker --app-version "$APPVER" --dest dist \
    || { echo "[ERRORE] Creazione del .dmg non riuscita."; exit 1; }
if [ "$ERM_PKG" = "1" ]; then
    jpackage --type pkg --app-image "$APP" --name ER-Maker --app-version "$APPVER" --dest dist \
        || echo "[AVVISO] .pkg non creato."
fi
cp packaging/mac/uninstall-mac.command "dist/Disinstalla ER-Maker.command"
chmod +x "dist/Disinstalla ER-Maker.command"
echo; echo "[FATTO] File in dist/:"; ls -1 dist
echo
echo "Installa:  apri il .dmg e trascina ER-Maker in Applicazioni."
echo "Primo avvio: l'app non e' firmata/notarizzata da Apple, quindi macOS la blocca."
echo "  -> clic destro su ER-Maker > Apri > Apri   (oppure: xattr -dr com.apple.quarantine /Applications/ER-Maker.app)"
echo "Disinstalla: doppio click su 'Disinstalla ER-Maker.command' (elimina app, impostazioni e progetti)."
