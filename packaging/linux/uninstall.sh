#!/bin/sh
# ER-Maker - disinstallazione su Linux
# Elimina: la cartella del programma, le impostazioni (~/.config/er-maker) e
# i progetti/esportazioni (~/Documents/ER-Maker).
#   ./uninstall.sh          chiede conferma (predefinito: si')
#   ./uninstall.sh --yes    senza domande
#   ./uninstall.sh --data-only   solo impostazioni e progetti (utile dopo "apt remove" del .deb)
set -u

HERE=$(cd "$(dirname "$0")" && pwd)
YES=0; DATA_ONLY=0
for a in "$@"; do
    case "$a" in
        -y|--yes) YES=1 ;;
        --data-only) DATA_ONLY=1 ;;
        --uninstall) ;;
        -h|--help) sed -n '2,8p' "$0"; exit 0 ;;
    esac
done

[ -n "${HOME:-}" ] && [ "$HOME" != "/" ] || { echo "HOME non impostata: interrompo." >&2; exit 1; }

# posizioni dell'installazione (se il programma e' stato installato con install.sh)
MODE=""; PREFIX=""; BIN_LINK=""; DESKTOP_FILE=""; ICON_FILE=""; MIME_FILE=""; MIME_DIR=""; APPS_DIR=""
if [ -f "$HERE/install.env" ]; then
    # shellcheck disable=SC1091
    . "$HERE/install.env"
fi

CONF_DIR="${XDG_CONFIG_HOME:-$HOME/.config}/er-maker"
DOCS_LIST="$HOME/Documents/ER-Maker"
if command -v xdg-user-dir >/dev/null 2>&1; then
    XD=$(xdg-user-dir DOCUMENTS 2>/dev/null || true)
    [ -n "$XD" ] && [ "$XD" != "$HOME" ] && [ "$XD/ER-Maker" != "$HOME/Documents/ER-Maker" ] && DOCS_LIST="$DOCS_LIST
$XD/ER-Maker"
fi

# cancella solo percorsi che finiscono con ER-Maker / er-maker
safe_rm() {
    case "$1" in
        */ER-Maker|*/er-maker) [ -e "$1" ] || [ -L "$1" ] && rm -rf -- "$1" && echo "  eliminato: $1" ;;
        *) echo "  saltato (percorso non previsto): $1" >&2 ;;
    esac
}

echo "ER-Maker verra' disinstallato. Saranno eliminati:"
[ "$DATA_ONLY" -eq 0 ] && [ -n "$PREFIX" ] && echo "  - programma:    $PREFIX"
echo "  - impostazioni: $CONF_DIR"
echo "$DOCS_LIST" | while IFS= read -r d; do echo "  - progetti:     $d   (NON recuperabili)"; done

if [ "$YES" -eq 0 ]; then
    if [ -t 0 ]; then
        printf "Continuare? [S/n] "
        read -r ANS
        case "$ANS" in n|N|no|NO) echo "Annullato."; exit 0 ;; esac
    else
        echo "Esecuzione non interattiva: aggiungi --yes per confermare." >&2
        exit 1
    fi
fi

if [ "$DATA_ONLY" -eq 0 ] && [ -n "$PREFIX" ]; then
    if [ "$MODE" = system ] && [ "$(id -u)" -ne 0 ]; then
        echo "Installazione di sistema: rilancia con sudo per rimuovere anche il programma." >&2
        exit 1
    fi
    [ -n "$BIN_LINK" ] && [ -L "$BIN_LINK" ] && rm -f "$BIN_LINK" && echo "  eliminato: $BIN_LINK"
    for f in "$DESKTOP_FILE" "$ICON_FILE" "$MIME_FILE"; do
        [ -n "$f" ] && [ -e "$f" ] && rm -f "$f" && echo "  eliminato: $f"
    done
    [ -n "$MIME_DIR" ] && command -v update-mime-database >/dev/null 2>&1 && update-mime-database "$MIME_DIR" >/dev/null 2>&1
    [ -n "$APPS_DIR" ] && command -v update-desktop-database >/dev/null 2>&1 && update-desktop-database "$APPS_DIR" >/dev/null 2>&1
fi

safe_rm "$CONF_DIR"
echo "$DOCS_LIST" | while IFS= read -r d; do safe_rm "$d"; done

# per ultima la cartella del programma (questo script ne fa parte)
if [ "$DATA_ONLY" -eq 0 ] && [ -n "$PREFIX" ]; then
    case "$PREFIX" in */ER-Maker) cd / && rm -rf -- "$PREFIX" && echo "  eliminato: $PREFIX" ;; esac
fi
echo "Disinstallazione completata."
