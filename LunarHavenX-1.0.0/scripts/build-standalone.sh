#!/usr/bin/env bash
# Compila o cliente LunarHavenX sem Forge (tweaker do LaunchWrapper). Requer JDK 9+ e internet.
set -euo pipefail
cd "$(dirname "$0")/.."
VERSION="$(cat client-standalone/VERSION)"
LIBS=build/standalone-libs
OUT=build/standalone-classes
mkdir -p "$LIBS" "$OUT" dist/client
fetch() { [ -s "$LIBS/$2" ] || curl -fsSL --retry 3 -o "$LIBS/$2" "$1"; }
fetch https://libraries.minecraft.net/net/minecraft/launchwrapper/1.12/launchwrapper-1.12.jar launchwrapper-1.12.jar
fetch https://repo1.maven.org/maven2/org/ow2/asm/asm-all/5.0.3/asm-all-5.0.3.jar asm-all-5.0.3.jar
rm -rf "$OUT"/*
javac --release 8 -encoding UTF-8 -cp "$LIBS/launchwrapper-1.12.jar:$LIBS/asm-all-5.0.3.jar" \
  -d "$OUT" $(find client-standalone/src/main/java -name '*.java')
# testes (sem Minecraft)
TOUT=build/standalone-test-classes; rm -rf "$TOUT"; mkdir -p "$TOUT"
javac --release 8 -encoding UTF-8 -cp "$OUT:$LIBS/launchwrapper-1.12.jar:$LIBS/asm-all-5.0.3.jar" -d "$TOUT" \
  $(find client-standalone/src/test/java -name '*.java')
java -cp "$TOUT:$OUT:$LIBS/launchwrapper-1.12.jar:$LIBS/asm-all-5.0.3.jar" com.lunarhavenx.client.tweak.StandaloneTests
JAR="dist/client/LunarHavenX-Standalone-$VERSION.jar"
rm -f dist/client/LunarHavenX-Standalone-*.jar
jar cf "$JAR" -C "$OUT" .
echo "OK -> $JAR"
