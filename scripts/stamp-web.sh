#!/bin/sh
# Scrive la versione della Release (e il repository) nei file del sito web (cartella docs/, quella che GitHub Pages pubblica):
#   docs/index.html   APP_VERSION / APP_REPO
#   docs/sw.js        VERSION   (cambia a ogni release: cosi' il browser scarica il nuovo service worker)
#   docs/version.json {"version":"3.0.2","files":[...]}   (la pagina lo legge per accorgersi del nuovo aggiornamento
#                                                         e per sapere quali file ci sono in docs/downloads/)
# Uso:  sh scripts/stamp-web.sh 3.0.2 [utente/repository] [file1 file2 ...]        (accetta anche v3.0.2)
#   i file elencati (nomi senza cartella) sono quelli presenti in docs/downloads/ per questa versione.
# Si puo' rilanciare quante volte si vuole, anche su file gia' timbrati da una release precedente: sostituisce il valore
# che c'e' (sia il segnaposto __APP_VERSION__ sia un numero) invece di cercare solo il segnaposto.
# Lo fa il workflow (job "Sito web") dopo la Release; in locale puoi provarlo su una copia del repository.
set -eu
cd "$(dirname "$0")/.."
V="${1:?Uso: stamp-web.sh <versione> [utente/repository] [file...]}"
V="${V#v}"
REPO="${2:-AragostaArrabbiata/ER-Maker}"
[ $# -ge 2 ] && shift 2 || shift 1
printf '%s' "$V" | grep -Eq '^[0-9]+(\.[0-9]+)*(-[0-9A-Za-z.-]+)?$' || { echo "Versione non valida: $V" >&2; exit 1; }
printf '%s' "$REPO" | grep -Eq '^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$' || { echo "Repository non valido: $REPO" >&2; exit 1; }
for f in docs/index.html docs/sw.js; do
    [ -f "$f" ] || { echo "File non trovato: $f" >&2; exit 1; }
done

# index.html:  const APP_VERSION='...',APP_REPO='...';
sed -i.bak -e "s|APP_VERSION='[^']*'|APP_VERSION='$V'|" -e "s|APP_REPO='[^']*'|APP_REPO='$REPO'|" docs/index.html
# sw.js:       const VERSION = '...';
sed -i.bak -e "s|^const VERSION = '[^']*';|const VERSION = '$V';|" docs/sw.js
rm -f docs/index.html.bak docs/sw.js.bak
grep -q "APP_VERSION='$V'" docs/index.html || { echo "Timbro di index.html non riuscito" >&2; exit 1; }
grep -q "^const VERSION = '$V';" docs/sw.js || { echo "Timbro di sw.js non riuscito" >&2; exit 1; }

# version.json
LIST=""
for n in "$@"; do
    printf '%s' "$n" | grep -Eq '^[A-Za-z0-9_.-]+$' || { echo "Nome file non valido: $n" >&2; exit 1; }
    LIST="${LIST:+$LIST,}\"$n\""
done
printf '{"version":"%s","files":[%s]}\n' "$V" "$LIST" > docs/version.json
grep -q "\"version\":\"$V\"" docs/version.json || { echo "Timbro di version.json non riuscito" >&2; exit 1; }
echo "Sito web impostato alla versione $V (repository $REPO)"
