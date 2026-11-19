#!/bin/sh
# Prepara Gradle 8.10.2 in .tools/ (scaricato una sola volta, serve internet solo la prima volta).
# Uso:  . tools/ensure-gradle.sh   ->  imposta la variabile GRADLE
GRADLE_VER="8.10.2"
TOOLS_DIR="${ERM_ROOT:-$PWD}/.tools"
GRADLE_HOME_LOCAL="$TOOLS_DIR/gradle-$GRADLE_VER"
if [ ! -x "$GRADLE_HOME_LOCAL/bin/gradle" ]; then
    echo "[INFO] Scarico Gradle $GRADLE_VER (una sola volta)..."
    mkdir -p "$TOOLS_DIR"
    URL="https://services.gradle.org/distributions/gradle-$GRADLE_VER-bin.zip"
    if command -v curl >/dev/null 2>&1; then curl -fL "$URL" -o "$TOOLS_DIR/gradle.zip"
    elif command -v wget >/dev/null 2>&1; then wget -O "$TOOLS_DIR/gradle.zip" "$URL"
    else echo "[ERRORE] Serve curl o wget per scaricare Gradle."; return 1 2>/dev/null || exit 1; fi
    if ! command -v unzip >/dev/null 2>&1; then echo "[ERRORE] Serve unzip (sudo apt install unzip)."; return 1 2>/dev/null || exit 1; fi
    unzip -q -o "$TOOLS_DIR/gradle.zip" -d "$TOOLS_DIR" || { echo "[ERRORE] Download di Gradle non riuscito: scarica Gradle $GRADLE_VER da https://gradle.org/releases ed estrailo in .tools/gradle-$GRADLE_VER"; return 1 2>/dev/null || exit 1; }
    rm -f "$TOOLS_DIR/gradle.zip"
    chmod +x "$GRADLE_HOME_LOCAL/bin/gradle"
fi
GRADLE="$GRADLE_HOME_LOCAL/bin/gradle"
export GRADLE
