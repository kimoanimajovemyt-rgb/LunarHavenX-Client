#!/usr/bin/env bash
# Compila launcher-core + client-core + launcher desktop, executa testes e gera o JAR.
# Requer JDK 17+ (javac e jar no PATH).
set -euo pipefail
cd "$(dirname "$0")/.."
rm -rf build dist
mkdir -p build/classes build/tests dist/client
find launcher-core client-core launcher-desktop -name '*.java' -print0 | xargs -0 javac --release 17 -encoding UTF-8 -d build/classes
javac --release 17 -encoding UTF-8 -cp build/classes -d build/tests tests/src/CoreTests.java
java -cp build/classes:build/tests CoreTests
cp -r launcher-desktop/src/main/resources/assets build/classes/
printf 'Main-Class: com.lunarhavenx.launcher.desktop.Main\n' > build/manifest.txt
jar --create --file dist/LunarHavenX-Launcher.jar --manifest build/manifest.txt -C build/classes .
if compgen -G 'client-mod/prebuilt/LunarHavenX-Client-*.jar' > /dev/null; then
  cp client-mod/prebuilt/LunarHavenX-Client-*.jar dist/client/
fi
echo "OK -> dist/LunarHavenX-Launcher.jar"
