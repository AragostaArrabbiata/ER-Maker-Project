#!/bin/bash
# ER-Maker - disinstallazione su macOS (doppio click, si apre il Terminale).
# Elimina l'app, le impostazioni (~/Library/Application Support/ER-Maker) e
# i progetti/esportazioni (~/Documents/ER-Maker).
YES=0; [ "$1" = "--yes" ] || [ "$1" = "-y" ] && YES=1

[ -n "$HOME" ] && [ "$HOME" != "/" ] || { echo "HOME non impostata."; exit 1; }
APPS=("/Applications/ER-Maker.app" "$HOME/Applications/ER-Maker.app")
DATA=("$HOME/Library/Application Support/ER-Maker" "$HOME/Library/Caches/ER-Maker" "$HOME/Library/Logs/ER-Maker" "$HOME/Documents/ER-Maker")

echo "ER-Maker verra' disinstallato. Saranno eliminati:"
for p in "${APPS[@]}"; do [ -e "$p" ] && echo "  - programma:    $p"; done
for p in "${DATA[@]}"; do [ -e "$p" ] && echo "  - dati:         $p"; done
echo "(I progetti in ~/Documents/ER-Maker NON sono recuperabili.)"

if [ "$YES" -eq 0 ]; then
    printf "Continuare? [S/n] "
    read -r ANS
    case "$ANS" in n|N|no|NO) echo "Annullato."; exit 0 ;; esac
fi

osascript -e 'tell application "ER-Maker" to quit' >/dev/null 2>&1
sleep 1
for p in "${APPS[@]}" "${DATA[@]}"; do
    case "$p" in
        */ER-Maker|*/ER-Maker.app) [ -e "$p" ] && rm -rf -- "$p" && echo "  eliminato: $p" ;;
    esac
done
echo "Disinstallazione completata."
