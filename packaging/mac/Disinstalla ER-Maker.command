#!/bin/bash
# ER-Maker - disinstallazione (versione zip, macOS). Doppio click: si apre il Terminale.
# Mostra cosa verra' eliminato, chiede UNA conferma e poi cancella:
#   - la cartella intera scaricata con lo zip (quella che contiene questo file e ER-Maker.app)
#   - ER-Maker.app copiata in /Applications o in ~/Applications
#   - ~/Library/Application Support/ER-Maker   impostazioni, salvataggi automatici, log (+ Caches, Logs)
#   - ~/Documents/ER-Maker                     progetti ed esportazioni (NON recuperabili)
# Senza conferma:  "Disinstalla ER-Maker.command" --yes
YES=0
for a in "$@"; do case "$a" in -y|--yes) YES=1 ;; esac; done

[ -n "$HOME" ] && [ "$HOME" != "/" ] || { echo "HOME non impostata."; exit 1; }
HERE="$(cd "$(dirname "$0")" && pwd -P)"
LEAF="$(basename "$HERE")"

APPS=("/Applications/ER-Maker.app" "$HOME/Applications/ER-Maker.app")
[ -d "$HERE/ER-Maker.app" ] && APPS=("$HERE/ER-Maker.app" "${APPS[@]}")
DATA=("$HOME/Library/Application Support/ER-Maker" "$HOME/Library/Caches/ER-Maker" "$HOME/Library/Logs/ER-Maker" "$HOME/Documents/ER-Maker")

# la cartella dello zip si elimina solo se e' proprio quella di ER-Maker (contiene ER-Maker.app, nome ER-Maker*)
FOLDER=""
if [ -d "$HERE/ER-Maker.app" ]; then
    case "$LEAF" in ER-Maker*) FOLDER="$HERE" ;; esac
    case "$HERE" in "$HOME"|/|/Applications|"$HOME/Applications"|"$HOME/Desktop"|"$HOME/Documents"|"$HOME/Downloads") FOLDER="" ;; esac
fi

echo "=============================================="
echo "  ER-Maker - Disinstallazione"
echo "=============================================="
echo
echo "Verranno eliminati:"
[ -n "$FOLDER" ] && echo "  - cartella:     $FOLDER"
for p in "${APPS[@]}"; do [ -e "$p" ] && echo "  - programma:    $p"; done
for p in "${DATA[@]}"; do [ -e "$p" ] && echo "  - dati:         $p"; done
echo "(I progetti in ~/Documents/ER-Maker NON sono recuperabili.)"
echo

if [ "$YES" -eq 0 ]; then
    printf "Vuoi continuare? [S/n] "
    read -r ANS
    case "$ANS" in n|N|no|NO) echo "Annullato: non e' stato cancellato nulla."; exit 0 ;; esac
fi

# chiude ER-Maker se e' aperto
osascript -e 'tell application "ER-Maker" to quit' >/dev/null 2>&1
sleep 1
pkill -x ER-Maker >/dev/null 2>&1
cd "$HOME" || cd /

for p in "${APPS[@]}" "${DATA[@]}"; do
    case "$p" in
        */ER-Maker|*/ER-Maker.app) if [ -e "$p" ]; then rm -rf -- "$p" && echo "  eliminato: $p"; fi ;;
    esac
done
# per ultima la cartella dello zip (questo script ne fa parte)
if [ -n "$FOLDER" ]; then
    PARENT="$(dirname "$FOLDER")"
    rm -rf -- "$FOLDER" && echo "  eliminato: $FOLDER"
    # cartella contenitore (es. ER-Maker-macOS creata dall'estrazione dello zip): si toglie solo se resta vuota
    case "$(basename "$PARENT")" in
        ER-Maker*) rmdir "$PARENT" 2>/dev/null && echo "  eliminato: $PARENT" ;;
    esac
fi
echo
echo "Disinstallazione completata. Puoi chiudere questa finestra."
exit 0
