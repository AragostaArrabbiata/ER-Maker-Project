#!/bin/sh
# Verifica che sia installato un JDK (non solo il JRE) versione 17 o superiore.
if ! command -v javac >/dev/null 2>&1; then
    echo "[ERRORE] Non trovo il JDK (comando javac)."
    echo "         Installa un JDK 21 (es. Eclipse Temurin: https://adoptium.net)"
    echo "         Debian/Ubuntu: sudo apt install openjdk-21-jdk   |   macOS: brew install --cask temurin@21"
    exit 1
fi
JV=$(javac -version 2>&1 | awk '/^javac/ {print $2; exit}')
JMAJOR=${JV%%.*}
case "$JMAJOR" in ''|*[!0-9]*) JMAJOR=0 ;; esac
if [ "$JMAJOR" -lt 17 ]; then
    echo "[ERRORE] Trovato JDK $JV: serve la versione 17 o superiore (consigliata 21)."
    exit 1
fi
echo "[OK] JDK $JV"
