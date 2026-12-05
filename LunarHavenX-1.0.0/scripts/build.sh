#!/usr/bin/env bash
# Compila launcher-core + client-core + launcher desktop, executa testes e gera o JAR.
# Requer JDK 17+ (javac e jar no PATH).
set -euo pipefail
cd "$(dirname "$0")/.."
rm -rf build dist
mkdir -p build/classes build/legacy-classes build/tests build/deps dist/client
curl -fL --retry 3 https://libraries.minecraft.net/net/minecraft/launchwrapper/1.12/launchwrapper-1.12.jar -o build/deps/launchwrapper-1.12.jar
curl -fL --retry 3 https://repo.maven.apache.org/maven2/org/ow2/asm/asm-debug-all/5.0.3/asm-debug-all-5.0.3.jar -o build/deps/asm-debug-all-5.0.3.jar
find launcher-core client-core launcher-desktop -name '*.java' -print0 | xargs -0 javac --release 17 -encoding UTF-8 -d build/classes
find client-legacy-1.8.9/src/main/java -name '*.java' -print0 | xargs -0 javac --release 8 -encoding UTF-8 -cp build/deps/launchwrapper-1.12.jar:build/deps/asm-debug-all-5.0.3.jar -d build/legacy-classes
javac --release 17 -encoding UTF-8 -cp build/classes:build/legacy-classes:build/deps/launchwrapper-1.12.jar:build/deps/asm-debug-all-5.0.3.jar -d build/tests tests/src/CoreTests.java
java -cp build/classes:build/legacy-classes:build/deps/launchwrapper-1.12.jar:build/deps/asm-debug-all-5.0.3.jar:build/tests CoreTests
cp -r launcher-desktop/src/main/resources/assets build/classes/
printf 'Main-Class: com.lunarhavenx.launcher.desktop.Main\n' > build/manifest.txt
jar --create --file dist/client/LunarHavenX-Client-1.8.9.jar -C build/legacy-classes .
mkdir -p build/classes/clients
cp dist/client/LunarHavenX-Client-1.8.9.jar build/classes/clients/LunarHavenX-Client-1.8.9.jar
jar --create --file dist/LunarHavenX-Launcher.jar --manifest build/manifest.txt -C build/classes .
if compgen -G 'client-mod/prebuilt/LunarHavenX-Client-*.jar' > /dev/null; then
  cp client-mod/prebuilt/LunarHavenX-Client-*.jar dist/client/
fi
echo "OK -> dist/LunarHavenX-Launcher.jar"
