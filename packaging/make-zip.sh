#!/bin/sh
# Crea lo zip da distribuire per un sistema operativo:  app + file di disinstallazione + LEGGIMI.
#   make-zip.sh <windows|linux|macos|android> <sorgente> <uscita.zip>
#     windows, linux : <sorgente> = cartella creata da "gradle jpackageImage" (build/jpackage/ER-Maker)
#     macos          : <sorgente> = ER-Maker.app (build/jpackage/ER-Maker.app)
#     android        : <sorgente> = file ER-Maker.apk (dist/ER-Maker.apk)
# Lo zip contiene un'unica cartella "ER-Maker": eliminandola si elimina tutto il programma.
set -eu
[ $# -eq 3 ] || { echo "Uso: $0 <windows|linux|macos|android> <sorgente> <uscita.zip>" >&2; exit 1; }
OS=$1; SRC=$2; OUT=$3
HERE=$(cd "$(dirname "$0")" && pwd)
command -v zip >/dev/null 2>&1 || command -v ditto >/dev/null 2>&1 || { echo "Serve 'zip' (sudo apt install zip)." >&2; exit 1; }

STAGE=$(mktemp -d "${TMPDIR:-/tmp}/er-maker-zip.XXXXXX")
trap 'rm -rf "$STAGE"' EXIT
D="$STAGE/ER-Maker"
mkdir -p "$D"

# i .bat vanno sempre con fine riga Windows (CRLF), qualunque sia il sistema che crea lo zip
crlf() { sed 's/\r$//; s/$/\r/' "$1" > "$2"; }
# gli script .sh / .command vanno sempre con fine riga Unix (LF): con CRLF dicono "bad interpreter" e non partono
lf() { sed 's/\r$//' "$1" > "$2"; }

case "$OS" in
    windows)
        [ -f "$SRC/ER-Maker.exe" ] || { echo "Immagine Windows non valida (manca ER-Maker.exe): $SRC" >&2; exit 1; }
        cp -R "$SRC/." "$D/"
        crlf "$HERE/windows/Disinstalla-ER-Maker.bat" "$D/Disinstalla-ER-Maker.bat"
        crlf "$HERE/windows/LEGGIMI.txt" "$D/LEGGIMI.txt" ;;
    linux)
        [ -f "$SRC/bin/ER-Maker" ] || { echo "Immagine Linux non valida (manca bin/ER-Maker): $SRC" >&2; exit 1; }
        cp -R "$SRC/." "$D/"
        lf "$HERE/linux/Disinstalla-ER-Maker.sh" "$D/Disinstalla-ER-Maker.sh"
        lf "$HERE/linux/LEGGIMI.txt" "$D/LEGGIMI.txt"
        [ "$(uname -s)" = Linux ] && printf '\nCostruito per processori: %s\n' "$(uname -m)" >> "$D/LEGGIMI.txt"
        chmod +x "$D/Disinstalla-ER-Maker.sh" "$D/bin/ER-Maker"
        [ -d "$D/lib/runtime/bin" ] && chmod +x "$D"/lib/runtime/bin/* 2>/dev/null || true ;;
    macos)
        [ -d "$SRC/Contents" ] || { echo "ER-Maker.app non valida: $SRC" >&2; exit 1; }
        cp -R "$SRC" "$D/ER-Maker.app"
        lf "$HERE/mac/Disinstalla ER-Maker.command" "$D/Disinstalla ER-Maker.command"
        lf "$HERE/mac/LEGGIMI.txt" "$D/LEGGIMI.txt"
        [ "$(uname -s)" = Darwin ] && printf '\nCostruito per processori: %s\n' "$(uname -m)" >> "$D/LEGGIMI.txt"
        chmod +x "$D/Disinstalla ER-Maker.command" ;;
    android)
        [ -f "$SRC" ] || { echo "File .apk non trovato: $SRC" >&2; exit 1; }
        cp "$SRC" "$D/ER-Maker.apk"
        cp "$HERE/android/LEGGIMI.txt" "$D/LEGGIMI.txt" ;;
    *) echo "Sistema operativo sconosciuto: $OS (usa windows, linux, macos o android)" >&2; exit 1 ;;
esac

mkdir -p "$(dirname "$OUT")"
OUT_ABS="$(cd "$(dirname "$OUT")" && pwd)/$(basename "$OUT")"
rm -f "$OUT_ABS"
if [ "$OS" = macos ] && command -v ditto >/dev/null 2>&1; then
    ditto -c -k --keepParent "$D" "$OUT_ABS"          # conserva permessi, link simbolici e firma dell'app
else
    (cd "$STAGE" && zip -q -r -y "$OUT_ABS" ER-Maker)  # -y: conserva i link simbolici
fi
echo "Creato: $OUT"
