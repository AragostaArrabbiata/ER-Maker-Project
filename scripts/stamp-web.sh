#!/bin/sh
# Scrive la versione della Release (e il repository) nei file della versione web:
#   web/index.html, web/sw.js, web/version.json   (sostituisce __APP_VERSION__ e __GITHUB_REPO__)
# Uso:  sh scripts/stamp-web.sh 3.0.1 [utente/repository]        (accetta anche v3.0.1)
# Lo fa il workflow prima di pubblicare il sito: nel repository i segnaposto restano com'e', cosi' in locale la
# versione web funziona normalmente senza controllare aggiornamenti.
set -eu
cd "$(dirname "$0")/.."
V="${1:?Uso: stamp-web.sh <versione> [utente/repository]}"
V="${V#v}"
REPO="${2:-AragostaArrabbiata/ER-Maker}"
printf '%s' "$V" | grep -Eq '^[0-9]+(\.[0-9]+)*(-[0-9A-Za-z.-]+)?$' || { echo "Versione non valida: $V" >&2; exit 1; }
printf '%s' "$REPO" | grep -Eq '^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$' || { echo "Repository non valido: $REPO" >&2; exit 1; }
for f in web/index.html web/sw.js web/version.json; do
    [ -f "$f" ] || { echo "File non trovato: $f" >&2; exit 1; }
    sed -i.bak -e "s|__APP_VERSION__|$V|g" -e "s|__GITHUB_REPO__|$REPO|g" "$f"
    rm -f "$f.bak"
done
grep -q "\"version\":\"$V\"" web/version.json || { echo "Timbro non riuscito" >&2; exit 1; }
echo "Versione web impostata a $V (repository $REPO)"
