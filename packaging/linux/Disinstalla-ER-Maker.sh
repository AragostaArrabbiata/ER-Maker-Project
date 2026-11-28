#!/bin/sh
# ER-Maker - disinstallazione (versione zip portabile, Linux)
# Doppio click (o:  sh Disinstalla-ER-Maker.sh) mostra cosa verra' eliminato, chiede UNA conferma
# e poi cancella:
#   - la cartella intera del programma (quella che contiene questo file)
#   - ~/.config/er-maker              impostazioni, salvataggi automatici, log
#   - ~/Documents/ER-Maker            progetti ed esportazioni (NON recuperabili)
# Senza conferma:  sh Disinstalla-ER-Maker.sh --yes
set -u

SELF_DIR=$(cd "$(dirname "$0")" && pwd -P)
SELF="$SELF_DIR/$(basename "$0")"
YES=0; IN_TERM=0
for a in "$@"; do
    case "$a" in
        -y|--yes) YES=1 ;;
        --in-terminal) IN_TERM=1 ;;
        -h|--help) sed -n '2,10p' "$0"; exit 0 ;;
    esac
done

# Se e' stato lanciato con un doppio click (nessun terminale), si riapre in una finestra di terminale.
if [ "$YES" -eq 0 ] && [ ! -t 0 ]; then
    for T in x-terminal-emulator gnome-terminal konsole xfce4-terminal mate-terminal lxterminal xterm; do
        command -v "$T" >/dev/null 2>&1 || continue
        case "$T" in
            gnome-terminal) exec "$T" -- sh "$SELF" --in-terminal ;;
            xfce4-terminal|mate-terminal) exec "$T" -x sh "$SELF" --in-terminal ;;
            *) exec "$T" -e sh "$SELF" --in-terminal ;;
        esac
    done
    echo "Nessun terminale trovato: apri un terminale ed esegui:  sh \"$SELF\"" >&2
    exit 1
fi

pause_end() { [ "$IN_TERM" -eq 1 ] && { printf "\nPremi Invio per chiudere..."; read -r _; }; return 0; }

[ -n "${HOME:-}" ] && [ "$HOME" != "/" ] || { echo "HOME non impostata: interrompo." >&2; pause_end; exit 1; }

APPDIR="$SELF_DIR"
LEAF=$(basename "$APPDIR")
# la cartella deve essere quella di ER-Maker (immagine jpackage: bin/ER-Maker + lib/) e non una cartella "di tutti"
if [ ! -f "$APPDIR/bin/ER-Maker" ] || [ ! -d "$APPDIR/lib" ]; then
    echo "[ERRORE] Questo file deve stare nella cartella di ER-Maker, accanto a bin/ e lib/." >&2
    echo "         Cartella controllata: $APPDIR" >&2
    echo "         Per sicurezza non cancello nulla." >&2
    pause_end; exit 1
fi
case "$APPDIR" in
    "$HOME"|/|/usr|/opt|/home|"$HOME/Desktop"|"$HOME/Documents"|"$HOME/Downloads") echo "[ERRORE] Cartella non valida: $APPDIR" >&2; pause_end; exit 1 ;;
esac
case "$LEAF" in Desktop|Documents|Downloads|Scrivania|Documenti|Scaricati) echo "[ERRORE] Cartella non valida: $APPDIR" >&2; pause_end; exit 1 ;; esac

CONF_DIR="${XDG_CONFIG_HOME:-$HOME/.config}/er-maker"
DOCS_LIST="$HOME/Documents/ER-Maker"
if command -v xdg-user-dir >/dev/null 2>&1; then
    XD=$(xdg-user-dir DOCUMENTS 2>/dev/null || true)
    if [ -n "$XD" ] && [ "$XD" != "$HOME" ] && [ "$XD/ER-Maker" != "$HOME/Documents/ER-Maker" ]; then
        DOCS_LIST="$DOCS_LIST
$XD/ER-Maker"
    fi
fi

# cancella solo percorsi che finiscono con ER-Maker / er-maker
safe_rm() {
    case "$1" in
        */ER-Maker|*/er-maker)
            if [ -e "$1" ] || [ -L "$1" ]; then
                rm -rf -- "$1" && echo "  eliminato: $1"
            fi ;;
        *) echo "  saltato (percorso non previsto): $1" >&2 ;;
    esac
}

echo "=============================================="
echo "  ER-Maker - Disinstallazione"
echo "=============================================="
echo
echo "Verranno eliminati:"
echo "  - programma:    $APPDIR"
echo "  - impostazioni: $CONF_DIR"
echo "$DOCS_LIST" | while IFS= read -r d; do echo "  - progetti:     $d   (NON recuperabili)"; done
echo

if [ "$YES" -eq 0 ]; then
    printf "Vuoi continuare? [S/n] "
    read -r ANS
    case "$ANS" in n|N|no|NO) echo "Annullato: non e' stato cancellato nulla."; pause_end; exit 0 ;; esac
fi

# chiude ER-Maker se e' aperto (solo i processi avviati da questa cartella)
for PID in $(pgrep -x ER-Maker 2>/dev/null); do
    EXE=$(readlink "/proc/$PID/exe" 2>/dev/null || true)
    case "$EXE" in "$APPDIR"/*) kill "$PID" 2>/dev/null || true ;; esac
done
sleep 1

safe_rm "$CONF_DIR"
echo "$DOCS_LIST" | while IFS= read -r d; do safe_rm "$d"; done

# per ultima la cartella del programma (questo script ne fa parte)
cd / || true
PARENT=$(dirname "$APPDIR")
rm -rf -- "$APPDIR" && echo "  eliminato: $APPDIR"
# cartella contenitore (es. ER-Maker-Linux creata dal gestore di archivi): si toglie solo se resta vuota
case "$(basename "$PARENT")" in
    ER-Maker*|er-maker*) rmdir "$PARENT" 2>/dev/null && echo "  eliminato: $PARENT" ;;
esac
echo
echo "Disinstallazione completata."
pause_end
exit 0
