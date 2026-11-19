#!/bin/sh
# ER-Maker - installer autoestraente per Linux.
#   sh ER-Maker-Setup-VERSION-linux-x64.run            installa per l'utente corrente
#   sudo sh ER-Maker-Setup-VERSION-linux-x64.run --system   per tutti gli utenti
#   sh ER-Maker-Setup-VERSION-linux-x64.run --uninstall --yes   disinstalla tutto
set -e
TMP=$(mktemp -d "${TMPDIR:-/tmp}/er-maker-setup.XXXXXX")
trap 'rm -rf "$TMP"' EXIT INT TERM
SKIP=$(awk '/^__ER_MAKER_ARCHIVE__$/ { print NR + 1; exit }' "$0")
tail -n +"$SKIP" "$0" | tar -xz -C "$TMP"
case " $* " in
    *" --uninstall "*)
        # disinstallazione "da file": cerca l'installazione dell'utente o di sistema
        for P in "${XDG_DATA_HOME:-$HOME/.local/share}/ER-Maker" /opt/ER-Maker; do
            [ -f "$P/uninstall.sh" ] && { sh "$P/uninstall.sh" "$@"; exit $?; }
        done
        echo "ER-Maker non risulta installato con questo installer: elimino solo impostazioni e progetti."
        sh "$TMP/ER-Maker-install/uninstall.sh" --data-only "$@"
        exit $? ;;
esac
sh "$TMP/ER-Maker-install/install.sh" "$@"
exit $?
__ER_MAKER_ARCHIVE__
