#!/bin/sh
# Prova l'app GIA' IMPACCHETTATA (Linux/macOS): controlla che riporti la versione giusta e che riesca a collegarsi in
# HTTPS alle GitHub Releases. Se il runtime ridotto di jlink non contiene jdk.crypto.ec, il collegamento fallisce e
# nessun utente potrebbe mai aggiornarsi: meglio accorgersene qui, prima di pubblicare la release.
#   sh scripts/update-selftest.sh <programma-di-avvio> <versione-attesa>
LAUNCHER="${1:?Uso: update-selftest.sh <programma> <versione-attesa>}"
EXPECTED="${2:?Uso: update-selftest.sh <programma> <versione-attesa>}"
OUT="$(mktemp "${TMPDIR:-/tmp}/erm-selftest.XXXXXX")"
echo "Provo: $LAUNCHER --update-selftest"
"$LAUNCHER" --update-selftest "$OUT" || true
echo "----- esito -----"; cat "$OUT"; echo "-----------------"
grep -q "^version=$EXPECTED\$" "$OUT" || { echo "[ERRORE] L'app non riporta la versione $EXPECTED: la versione del tag non e' arrivata nella build (vedi build.gradle)."; exit 1; }
grep -q '^RESULT=OK' "$OUT" || { echo "[ERRORE] L'app impacchettata non riesce a collegarsi a GitHub (HTTPS). Controlla che il runtime includa jdk.crypto.ec (build.gradle, jlink options)."; exit 1; }
echo "[OK] Versione e collegamento a GitHub verificati."
