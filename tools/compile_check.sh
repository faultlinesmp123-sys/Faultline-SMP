#!/usr/bin/env bash
# Compiles every plugin in plugins/ against the real Paper API (default 26.2; PAPER=26.3 = Paper's main branch, what 2.0 runs on; PAPER=1.21.11
# for the version the poms target), for environments that can't reach
# repo.papermc.io (Claude Code cloud sessions). It builds paper-api from PaperMC's GitHub source and pulls its
# dependencies from Maven Central, caching everything in $CACHE. This only checks that the code compiles;
# build the real jars with `mvn package` on the server.
#
# Usage: tools/compile_check.sh [PluginName ...]     (default: all plugins)
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PAPER="${PAPER:-26.2}"
case "$PAPER" in
  26.3)    GUAVA=33.6.0-jre GSON=2.14.0 FASTUTIL=8.5.18 LOG4J=2.26.0 SLF4J=2.0.17 ADVENTURE=5.2.0 REF="${PAPER_REF:-main}" ;;
  26.2)    GUAVA=33.6.0-jre GSON=2.14.0 FASTUTIL=8.5.18 LOG4J=2.26.0 SLF4J=2.0.17 ADVENTURE=5.2.0 ;;
  1.21.11) GUAVA=33.3.1-jre GSON=2.11.0 FASTUTIL=8.5.15 LOG4J=2.24.1 SLF4J=2.0.16 ADVENTURE=4.26.1 ;;
  *) echo "PAPER must be 26.3, 26.2 or 1.21.11"; exit 2 ;;
esac
CACHE="${CACHE:-${TMPDIR:-/tmp}/faultline-paper-api}/$PAPER"
mkdir -p "$CACHE"

if [ ! -f "$CACHE/papi.ok" ]; then
  echo "Building paper-api $PAPER into $CACHE (one time)..."
  rm -rf "$CACHE/paper" "$CACHE/brig" "$CACHE/papi" "$CACHE/deps"
  git clone -q --depth 1 --filter=blob:none --sparse -b "${REF:-ver/$PAPER}" https://github.com/PaperMC/Paper.git "$CACHE/paper"
  (cd "$CACHE/paper" && git sparse-checkout set paper-api)
  mkdir -p "$CACHE/deps"
  cat > "$CACHE/deps/pom.xml" <<EOF
<project xmlns="http://maven.apache.org/POM/4.0.0"><modelVersion>4.0.0</modelVersion>
<groupId>x</groupId><artifactId>deps</artifactId><version>1</version>
<dependencyManagement><dependencies><dependency><groupId>net.kyori</groupId><artifactId>adventure-bom</artifactId><version>$ADVENTURE</version><type>pom</type><scope>import</scope></dependency></dependencies></dependencyManagement>
<dependencies>
<dependency><groupId>com.google.guava</groupId><artifactId>guava</artifactId><version>$GUAVA</version></dependency>
<dependency><groupId>com.google.code.gson</groupId><artifactId>gson</artifactId><version>$GSON</version></dependency>
<dependency><groupId>org.yaml</groupId><artifactId>snakeyaml</artifactId><version>2.2</version></dependency>
<dependency><groupId>org.joml</groupId><artifactId>joml</artifactId><version>1.10.8</version></dependency>
<dependency><groupId>it.unimi.dsi</groupId><artifactId>fastutil</artifactId><version>$FASTUTIL</version></dependency>
<dependency><groupId>org.apache.logging.log4j</groupId><artifactId>log4j-api</artifactId><version>$LOG4J</version></dependency>
<dependency><groupId>org.slf4j</groupId><artifactId>slf4j-api</artifactId><version>$SLF4J</version></dependency>
<dependency><groupId>net.md-5</groupId><artifactId>bungeecord-chat</artifactId><version>1.21-R0.2</version></dependency>
<dependency><groupId>net.kyori</groupId><artifactId>adventure-api</artifactId></dependency>
<dependency><groupId>net.kyori</groupId><artifactId>adventure-text-minimessage</artifactId></dependency>
<dependency><groupId>net.kyori</groupId><artifactId>adventure-text-serializer-gson</artifactId></dependency>
<dependency><groupId>net.kyori</groupId><artifactId>adventure-text-serializer-legacy</artifactId></dependency>
<dependency><groupId>net.kyori</groupId><artifactId>adventure-text-serializer-plain</artifactId></dependency>
<dependency><groupId>net.kyori</groupId><artifactId>adventure-text-logger-slf4j</artifactId></dependency>
<dependency><groupId>org.apache.maven</groupId><artifactId>maven-resolver-provider</artifactId><version>3.9.6</version></dependency>
<dependency><groupId>org.apache.maven.resolver</groupId><artifactId>maven-resolver-connector-basic</artifactId><version>1.9.18</version></dependency>
<dependency><groupId>org.apache.maven.resolver</groupId><artifactId>maven-resolver-transport-http</artifactId><version>1.9.18</version></dependency>
<dependency><groupId>org.jetbrains</groupId><artifactId>annotations</artifactId><version>26.0.2</version></dependency>
<dependency><groupId>org.checkerframework</groupId><artifactId>checker-qual</artifactId><version>3.49.2</version></dependency>
<dependency><groupId>org.jspecify</groupId><artifactId>jspecify</artifactId><version>1.0.0</version></dependency>
</dependencies></project>
EOF
  (cd "$CACHE/deps" && mvn -q -B dependency:copy-dependencies -DoutputDirectory=lib)
  # Brigadier isn't on Maven Central: build it from Mojang's source
  git clone -q --depth 1 https://github.com/Mojang/brigadier.git "$CACHE/brig"
  mkdir -p "$CACHE/brig/out"
  javac -nowarn -d "$CACHE/brig/out" $(find "$CACHE/brig/src/main/java" -name '*.java')
  (cd "$CACHE/brig/out" && jar cf "$CACHE/deps/lib/brigadier.jar" .)
  # 26.3's API uses Java 22's unnamed variables (_); this box has JDK 21: give them names
  grep -rlE 'catch \([A-Za-z.| ]+ _\)|\(_, |, _\)|, _, ' "$CACHE/paper/paper-api/src" --include='*.java' 2>/dev/null | while read -r f; do
    sed -i -E 's/catch \(([A-Za-z.| ]+) _\)/catch (\1 ignored_)/g; s/\(_, /(unused_, /g; s/, _\)/, unused2_)/g; s/, _, /, unused3_, /g' "$f"
  done
  find "$CACHE/paper/paper-api/src/main/java" "$CACHE/paper/paper-api/src/generated/java" -name '*.java' > "$CACHE/papi-src.txt"
  mkdir -p "$CACHE/papi"
  javac -J-Xmx3g -proc:none --release 21 -nowarn -encoding UTF-8 -d "$CACHE/papi" \
    -cp "$(ls "$CACHE"/deps/lib/*.jar | tr '\n' ':')" @"$CACHE/papi-src.txt"
  touch "$CACHE/papi.ok"
fi

CP="$CACHE/papi:$(ls "$CACHE"/deps/lib/*.jar | tr '\n' ':')"
# compile-time only libraries (TerraformGenerator for FaultlineWorld): never bundled
CP="$CP:$(ls "$ROOT"/tools/lib/*.jar 2>/dev/null | tr '\n' ':')"
cd "$ROOT/plugins"
PLUGINS=("$@"); [ ${#PLUGINS[@]} -eq 0 ] && PLUGINS=(*/)
status=0
for p in "${PLUGINS[@]}"; do
  p="${p%/}"
  if [ "$p" = BedrockSimpleVoicechat ] && [ -z "${SVC_API:-}" ]; then echo "SKIP  $p (needs SVC_API=<voicechat api jar>: tools/build_bedrockvc.sh)"; continue; fi
  out="$CACHE/build/$p"; rm -rf "$out"; mkdir -p "$out"
  if javac -proc:none --release 21 -nowarn -encoding UTF-8 -d "$out" -cp "$CP${SVC_API:+:$SVC_API}" $(find "$p/src/main/java" -name '*.java') 2> "$out.log"; then
    echo "OK    $p"
  else
    echo "FAIL  $p"; grep -E "error" "$out.log" | head -20; status=1
  fi
done
exit $status
