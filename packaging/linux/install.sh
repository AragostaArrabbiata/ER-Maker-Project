#!/bin/sh
# ER-Maker - installazione su Linux
#   ./install.sh            installa solo per l'utente corrente (~/.local/share/ER-Maker, senza sudo)
#   sudo ./install.sh --system   installa per tutti gli utenti (/opt/ER-Maker)
set -eu

APP="ER-Maker"
HERE=$(cd "$(dirname "$0")" && pwd)
MODE=user

for a in "$@"; do
    case "$a" in
        --system) MODE=system ;;
        --uninstall) exec sh "$HERE/uninstall.sh" "$@" ;;
        -h|--help)
            echo "Uso: $0 [--system]"
            echo "  (nessuna opzione)  installa per l'utente corrente, senza permessi di amministratore"
            echo "  --system           installa per tutti gli utenti in /opt/ER-Maker (serve root)"
            exit 0 ;;
    esac
done

if [ "$MODE" = system ]; then
    [ "$(id -u)" -eq 0 ] || { echo "Per --system servono i permessi di amministratore: usa sudo." >&2; exit 1; }
    PREFIX="/opt/$APP"; BIN_DIR="/usr/local/bin"; APPS_DIR="/usr/share/applications"
    ICON_DIR="/usr/share/icons/hicolor/256x256/apps"; MIME_DIR="/usr/share/mime"
else
    [ -n "${HOME:-}" ] && [ "$HOME" != "/" ] || { echo "HOME non impostata." >&2; exit 1; }
    DATA="${XDG_DATA_HOME:-$HOME/.local/share}"
    PREFIX="$DATA/$APP"; BIN_DIR="$HOME/.local/bin"; APPS_DIR="$DATA/applications"
    ICON_DIR="$DATA/icons/hicolor/256x256/apps"; MIME_DIR="$DATA/mime"
fi

[ -d "$HERE/app" ] || { echo "Cartella 'app' non trovata accanto a install.sh." >&2; exit 1; }

echo "Installazione di $APP in $PREFIX ..."
rm -rf "$PREFIX"
mkdir -p "$PREFIX" "$BIN_DIR" "$APPS_DIR" "$ICON_DIR" "$MIME_DIR/packages"
cp -R "$HERE/app/." "$PREFIX/"
chmod -R u+rwX,go+rX "$PREFIX"
[ -f "$PREFIX/bin/$APP" ] && chmod +x "$PREFIX/bin/$APP"
[ -d "$PREFIX/lib/runtime/bin" ] && chmod +x "$PREFIX"/lib/runtime/bin/* 2>/dev/null || true

# icona
ICON_SRC=""
for c in "$PREFIX/lib/$APP.png" "$HERE/er-maker.png"; do [ -f "$c" ] && { ICON_SRC="$c"; break; }; done
[ -n "$ICON_SRC" ] && cp "$ICON_SRC" "$ICON_DIR/er-maker.png"

# comando da terminale
ln -sf "$PREFIX/bin/$APP" "$BIN_DIR/er-maker"

# voce di menu + associazione dei file .erm
cat > "$APPS_DIR/er-maker.desktop" <<DESK
[Desktop Entry]
Type=Application
Name=ER-Maker
GenericName=ER / UML modeller
Comment=Modellatore ER e UML
Exec=$PREFIX/bin/$APP %f
Icon=er-maker
Terminal=false
Categories=Development;Education;Graphics;
MimeType=application/x-er-maker-project;
StartupWMClass=com-ermaker-Launcher
DESK
cat > "$MIME_DIR/packages/er-maker.xml" <<'MIMEXML'
<?xml version="1.0" encoding="UTF-8"?>
<mime-info xmlns="http://www.freedesktop.org/standards/shared-mime-info">
  <mime-type type="application/x-er-maker-project">
    <comment>ER-Maker Project</comment>
    <glob pattern="*.erm"/>
  </mime-type>
</mime-info>
MIMEXML
command -v update-mime-database >/dev/null 2>&1 && update-mime-database "$MIME_DIR" >/dev/null 2>&1 || true
command -v update-desktop-database >/dev/null 2>&1 && update-desktop-database "$APPS_DIR" >/dev/null 2>&1 || true
command -v gtk-update-icon-cache >/dev/null 2>&1 && gtk-update-icon-cache -q -t "$(dirname "$(dirname "$(dirname "$ICON_DIR")")")" >/dev/null 2>&1 || true
[ "$MODE" = user ] && command -v xdg-mime >/dev/null 2>&1 && xdg-mime default er-maker.desktop application/x-er-maker-project >/dev/null 2>&1 || true

# disinstallatore + elenco di cio' che e' stato installato
cp "$HERE/uninstall.sh" "$PREFIX/uninstall.sh"
chmod +x "$PREFIX/uninstall.sh"
cat > "$PREFIX/install.env" <<ENV
MODE=$MODE
PREFIX=$PREFIX
BIN_LINK=$BIN_DIR/er-maker
DESKTOP_FILE=$APPS_DIR/er-maker.desktop
ICON_FILE=$ICON_DIR/er-maker.png
MIME_FILE=$MIME_DIR/packages/er-maker.xml
MIME_DIR=$MIME_DIR
APPS_DIR=$APPS_DIR
ENV

echo
echo "Fatto. Avvia ER-Maker dal menu delle applicazioni oppure con il comando: er-maker"
case ":$PATH:" in *":$BIN_DIR:"*) ;; *) echo "(Per usare il comando 'er-maker' aggiungi $BIN_DIR al PATH.)" ;; esac
echo "Per disinstallare (programma, impostazioni e progetti): $PREFIX/uninstall.sh"
