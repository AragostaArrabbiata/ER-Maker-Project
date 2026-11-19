#!/bin/sh
# Crea l'installer autoestraente .run a partire dall'immagine dell'app (cartella prodotta da jpackage).
#   make-run.sh <cartella-app-image> <versione> <file-di-uscita.run>
set -eu
[ $# -eq 3 ] || { echo "Uso: $0 <app-image> <versione> <uscita.run>" >&2; exit 1; }
APPIMG=$1; VER=$2; OUT=$3
HERE=$(cd "$(dirname "$0")" && pwd)
[ -d "$APPIMG/bin" ] || { echo "App image non valida (manca bin/): $APPIMG" >&2; exit 1; }
STAGE=$(mktemp -d "${TMPDIR:-/tmp}/er-maker-stage.XXXXXX")
trap 'rm -rf "$STAGE"' EXIT
mkdir -p "$STAGE/ER-Maker-install"
cp -R "$APPIMG" "$STAGE/ER-Maker-install/app"
cp "$HERE/install.sh" "$HERE/uninstall.sh" "$STAGE/ER-Maker-install/"
echo "$VER" > "$STAGE/ER-Maker-install/VERSION"
tar -czf "$STAGE/payload.tgz" -C "$STAGE" ER-Maker-install
mkdir -p "$(dirname "$OUT")"
cat "$HERE/run-stub.sh" "$STAGE/payload.tgz" > "$OUT"
chmod +x "$OUT"
echo "Creato: $OUT"
