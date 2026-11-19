#!/bin/sh
# Crea l'installer Linux di ER-Maker:  dist/ER-Maker-Setup-<versione>-linux-<arch>.run  (+ .deb / .rpm se possibile)
# Va eseguito SU LINUX (l'app contiene il runtime Java e JavaFX della piattaforma su cui si costruisce).
cd "$(dirname "$0")" || exit 1
APPVER="3.0.0"

echo "=============================================="
echo "  ER-Maker $APPVER - Creazione installer Linux"
echo "=============================================="
echo; echo "[1/3] Controllo JDK..."
sh tools/check-jdk.sh || exit 1
command -v jpackage >/dev/null 2>&1 || { echo "[ERRORE] jpackage non trovato: il JDK e' incompleto (serve il JDK, non il solo JRE)."; exit 1; }
command -v objcopy >/dev/null 2>&1 || echo "[AVVISO] 'objcopy' non trovato: se la build fallisce installa binutils (sudo apt install binutils)."

echo; echo "[2/3] Compilo l'applicazione e creo l'immagine con runtime Java incluso (la prima volta scarica JavaFX: serve internet)..."
. tools/ensure-gradle.sh || exit 1
"$GRADLE" --no-daemon clean jpackageImage || { echo "[ERRORE] Build non riuscita: leggi i messaggi qui sopra."; exit 1; }
APPIMG="build/jpackage/ER-Maker"
[ -x "$APPIMG/bin/ER-Maker" ] || { echo "[ERRORE] $APPIMG/bin/ER-Maker non e' stato creato."; exit 1; }
echo "[OK] Applicazione portabile pronta: $APPIMG/bin/ER-Maker"

echo; echo "[3/3] Creo l'installer in dist/ ..."
mkdir -p dist
case "$(uname -m)" in x86_64) ARCH=x64 ;; aarch64|arm64) ARCH=arm64 ;; *) ARCH=$(uname -m) ;; esac
RUN="dist/ER-Maker-Setup-$APPVER-linux-$ARCH.run"
sh packaging/linux/make-run.sh "$APPIMG" "$APPVER" "$RUN" || exit 1

# pacchetti .deb / .rpm (facoltativi, se gli strumenti sono presenti)
if command -v dpkg-deb >/dev/null 2>&1 && command -v fakeroot >/dev/null 2>&1; then
    jpackage --type deb --app-image "$APPIMG" --name ER-Maker --linux-package-name er-maker \
        --app-version "$APPVER" --vendor ER-Maker --description "ER-Maker - Modellatore ER e UML" \
        --linux-shortcut --linux-menu-group "Development;Education" \
        --file-associations packaging/erm-association.properties --dest dist \
        || echo "[AVVISO] Pacchetto .deb non creato (l'installer .run e' comunque pronto)."
else
    echo "[INFO] .deb saltato (servono dpkg-deb e fakeroot)."
fi
if command -v rpmbuild >/dev/null 2>&1; then
    jpackage --type rpm --app-image "$APPIMG" --name ER-Maker --linux-package-name er-maker \
        --app-version "$APPVER" --vendor ER-Maker --description "ER-Maker - Modellatore ER e UML" \
        --linux-shortcut --file-associations packaging/erm-association.properties --dest dist \
        || echo "[AVVISO] Pacchetto .rpm non creato (l'installer .run e' comunque pronto)."
else
    echo "[INFO] .rpm saltato (serve rpmbuild)."
fi

echo; echo "[FATTO] File in dist/:"; ls -1 dist
echo
echo "Installa con:   sh $RUN          (solo per te, senza sudo)"
echo "                sudo sh $RUN --system   (per tutti gli utenti)"
echo "Disinstalla:    sh $RUN --uninstall --yes   (elimina programma, impostazioni e progetti)"
