#!/bin/sh
# Copia gli zip gia' creati in dist/ (Windows, Linux, macOS, macOS-AppleSilicon, Android) in web/downloads/,
# da dove li scarica il pulsante "Scarica app" della pagina web.
cd "$(dirname "$0")" || exit 1
mkdir -p web/downloads
N=0
for OS in Windows Linux macOS macOS-AppleSilicon Android; do
    if [ -f "dist/ER-Maker-$OS.zip" ]; then
        cp "dist/ER-Maker-$OS.zip" web/downloads/ && echo "[OK]     web/downloads/ER-Maker-$OS.zip" && N=$((N+1))
    else
        case "$OS" in macOS|macOS-AppleSilicon) B=mac ;; *) B=$(echo "$OS" | tr 'A-Z' 'a-z') ;; esac
        echo "[MANCA]  dist/ER-Maker-$OS.zip   (si crea con build-zip-$B.*)"
    fi
done
[ "$N" -gt 0 ] || { echo "Nessuno zip in dist/: esegui prima i build-zip-*"; exit 1; }
echo "[FATTO] $N zip copiati in web/downloads/"
