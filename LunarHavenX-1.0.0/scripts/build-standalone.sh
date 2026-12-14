#!/usr/bin/env bash
# Compila o cliente LunarHavenX sem Forge. Requer JDK 17+, internet e ter rodado scripts/build.sh antes
# (precisa de build/classes do launcher para baixar o Minecraft 1.8.9 com --prepare-dev).
#
# Etapas:
#  1. tweaker + injetor (LaunchWrapper + ASM 5), com testes
#  2. Minecraft 1.8.9 vanilla + bibliotecas (launcher --prepare-dev) e mapeamentos MCP (srg + stable_22)
#  3. McTool deobf: jar do Minecraft com nomes legíveis, só para compilar
#  4. compila o cliente contra ele; McTool reobf traduz de volta para os nomes ofuscados do jogo
#  5. McTool hooks gera lhx-hooks.txt; tudo vira dist/client/LunarHavenX-Standalone-<versão>.jar
set -euo pipefail
cd "$(dirname "$0")/.."
VERSION="$(cat client-standalone/VERSION)"
LIBS=build/standalone-libs
OUT=build/standalone-classes
DEV=build/dev
mkdir -p "$LIBS" "$OUT" "$DEV" dist/client
FORGE_MVN=https://maven.minecraftforge.net
# fetch <arquivo-de-saida> <url> [url-alternativa ...]  (o Maven Central às vezes responde 429/404 para IPs do CI)
fetch() {
  local out="$LIBS/$1"; shift
  [ -s "$out" ] && return 0
  local url
  for url in "$@"; do
    if curl -fsSL --retry 3 --retry-all-errors --retry-delay 4 -o "$out" "$url"; then return 0; fi
    echo "aviso: falhou $url, tentando o próximo" >&2
  done
  rm -f "$out"
  echo "ERRO: não foi possível baixar $1 (tentei $*)" >&2
  return 1
}
mvn_fetch() { # mvn_fetch <arquivo> <caminho-no-maven>
  fetch "$1" "https://repo1.maven.org/maven2/$2" "https://repo.maven.apache.org/maven2/$2" \
        "https://maven-central.storage-download.googleapis.com/maven2/$2"
}
fetch launchwrapper-1.12.jar https://libraries.minecraft.net/net/minecraft/launchwrapper/1.12/launchwrapper-1.12.jar
mvn_fetch asm-all-5.0.3.jar org/ow2/asm/asm-all/5.0.3/asm-all-5.0.3.jar
mvn_fetch asm-9.7.1.jar org/ow2/asm/asm/9.7.1/asm-9.7.1.jar
mvn_fetch asm-commons-9.7.1.jar org/ow2/asm/asm-commons/9.7.1/asm-commons-9.7.1.jar
mvn_fetch asm-tree-9.7.1.jar org/ow2/asm/asm-tree/9.7.1/asm-tree-9.7.1.jar
fetch mcp-srg.zip $FORGE_MVN/de/oceanlabs/mcp/mcp/1.8.9/mcp-1.8.9-srg.zip
fetch mcp-stable.zip $FORGE_MVN/de/oceanlabs/mcp/mcp_stable/22-1.8.9/mcp_stable-22-1.8.9.zip

# 1. tweaker + injetor ------------------------------------------------------------------------
rm -rf "$OUT"/*
javac --release 8 -encoding UTF-8 -cp "$LIBS/launchwrapper-1.12.jar:$LIBS/asm-all-5.0.3.jar" \
  -d "$OUT" $(find client-standalone/src/main/java -name '*.java')
TOUT=build/standalone-test-classes; rm -rf "$TOUT"; mkdir -p "$TOUT"
javac --release 8 -encoding UTF-8 -cp "$OUT:$LIBS/launchwrapper-1.12.jar:$LIBS/asm-all-5.0.3.jar" -d "$TOUT" \
  $(find client-standalone/src/test/java -name '*.java')
java -cp "$TOUT:$OUT:$LIBS/launchwrapper-1.12.jar:$LIBS/asm-all-5.0.3.jar" com.lunarhavenx.client.tweak.StandaloneTests

# 2. Minecraft + mapeamentos ------------------------------------------------------------------
[ -f build/classes/com/lunarhavenx/launcher/desktop/Main.class ] || { echo "rode scripts/build.sh antes" >&2; exit 1; }
java -cp build/classes com.lunarhavenx.launcher.desktop.Main --prepare-dev "$DEV"
ASMCP="$LIBS/asm-9.7.1.jar:$LIBS/asm-commons-9.7.1.jar:$LIBS/asm-tree-9.7.1.jar"
TOOL=build/mctool-classes; rm -rf "$TOOL"; mkdir -p "$TOOL"
javac --release 8 -encoding UTF-8 -cp "$ASMCP" -d "$TOOL" client-standalone/tools/src/com/lunarhavenx/tools/McTool.java
MCTOOL="java -cp $TOOL:$ASMCP com.lunarhavenx.tools.McTool"

# 3. jar do Minecraft com nomes legíveis (só para compilar) ------------------------------------
$MCTOOL deobf "$DEV/minecraft.jar" "$LIBS/mcp-srg.zip" "$LIBS/mcp-stable.zip" "$DEV/minecraft-mcp.jar"

# 4. compila o cliente e traduz de volta para os nomes do jogo ----------------------------------
LIBCP="$(paste -sd: "$DEV/libs.txt")"
CC=build/client-classes; rm -rf "$CC"; mkdir -p "$CC"
javac --release 8 -encoding UTF-8 -nowarn -cp "$DEV/minecraft-mcp.jar:$LIBCP" -d "$CC" \
  $(find client-standalone/src/client/java -name '*.java')
RO=build/client-reobf; rm -rf "$RO"; mkdir -p "$RO"
$MCTOOL reobf "$CC" "$DEV/minecraft-mcp.jar" "$LIBS/mcp-srg.zip" "$LIBS/mcp-stable.zip" "$RO"

# 5. ganchos e empacotamento ---------------------------------------------------------------------
$MCTOOL hooks client-standalone/hooks.spec "$LIBS/mcp-srg.zip" "$LIBS/mcp-stable.zip" "$OUT/lhx-hooks.txt"
JAR="dist/client/LunarHavenX-Standalone-$VERSION.jar"
rm -f dist/client/LunarHavenX-Standalone-*.jar
jar cf "$JAR" -C "$OUT" . -C "$RO" . -C client-standalone/src/client/resources .
echo "OK -> $JAR"
