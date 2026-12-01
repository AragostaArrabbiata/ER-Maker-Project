#!/bin/sh
# Test della logica (senza interfaccia grafica) - Linux / macOS
cd "$(dirname "$0")" || exit 1
sh tools/check-jdk.sh || exit 1
rm -rf build/selftest && mkdir -p build/selftest
S=src/main/java/com/ermaker
javac -encoding UTF-8 -nowarn -d build/selftest tests/SelfTest.java tests/XmlTest.java tests/UmlTest.java tests/UpdateTest.java \
    $S/model/*.java $S/util/*.java $S/io/*.java $S/layout/*.java $S/core/*.java \
    $S/service/AppPaths.java $S/service/AppLog.java $S/service/Settings.java $S/update/*.java || exit 1
java -cp build/selftest SelfTest || exit 1
java -cp build/selftest XmlTest || exit 1
java -cp build/selftest UmlTest || exit 1
java -cp build/selftest UpdateTest || exit 1
echo; echo "Tutti i test sono passati."
