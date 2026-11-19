#!/bin/sh
# Raccoglie gli installer gia' creati in dist/ (esclusa l'.apk) nel file web/downloads/ER-Maker.zip.
cd "$(dirname "$0")" || exit 1
[ -d dist ] && [ -n "$(ls -A dist 2>/dev/null)" ] || { echo "dist/ e' vuota: esegui prima i build-installer-*"; exit 1; }
command -v zip >/dev/null 2>&1 || { echo "Serve zip (sudo apt install zip)"; exit 1; }
mkdir -p web/downloads; rm -f web/downloads/ER-Maker.zip
(cd dist && zip -r ../web/downloads/ER-Maker.zip . -x ER-Maker.apk) && echo "[FATTO] web/downloads/ER-Maker.zip"
