#!/bin/sh
# Avvia ER-Maker in modalita' sviluppo (Linux / macOS)
cd "$(dirname "$0")" || exit 1
sh tools/check-jdk.sh || exit 1
. tools/ensure-gradle.sh || exit 1
"$GRADLE" run
