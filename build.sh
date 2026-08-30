#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"

ANTLR_VERSION="4.13.2"
ANTLR_DIR="$ROOT/.tools"
ANTLR_JAR="$ANTLR_DIR/antlr-$ANTLR_VERSION-complete.jar"
ANTLR_URL="https://www.antlr.org/download/antlr-$ANTLR_VERSION-complete.jar"
GENERATED_DIR="$ROOT/build/generated-src/antlr"

# Never leave a compiler JAR from an older handwritten-parser build behind.
rm -f build/flask-jinja-compiler.jar
mkdir -p "$ANTLR_DIR"
if [[ ! -f "$ANTLR_JAR" ]]; then
  echo "ANTLR $ANTLR_VERSION not found; downloading the official complete JAR..."
  if command -v curl >/dev/null 2>&1; then
    curl -fL "$ANTLR_URL" -o "$ANTLR_JAR"
  elif command -v wget >/dev/null 2>&1; then
    wget -O "$ANTLR_JAR" "$ANTLR_URL"
  else
    echo "ERROR: curl or wget is required once to download ANTLR $ANTLR_VERSION." >&2
    exit 1
  fi
fi

rm -rf build/classes build/test-classes build/antlr-runtime "$GENERATED_DIR"
rm -f build/main-sources.txt build/test-sources.txt
mkdir -p build/classes build/test-classes build/antlr-runtime "$GENERATED_DIR"

pushd src/main/antlr >/dev/null
java -jar "$ANTLR_JAR" -Dlanguage=Java -visitor -no-listener \
  -Xexact-output-dir -o "$GENERATED_DIR" \
  PythonLexer.g4 JinjaLexer.g4 HtmlLexer.g4 CssLexer.g4
java -jar "$ANTLR_JAR" -Dlanguage=Java -visitor -no-listener \
  -Xexact-output-dir -lib "$GENERATED_DIR" -o "$GENERATED_DIR" \
  PythonParser.g4 JinjaParser.g4 HtmlParser.g4 CssParser.g4
popd >/dev/null

find src/main/java "$GENERATED_DIR" -name '*.java' -print | LC_ALL=C sort | sed 's/.*/"&"/' > build/main-sources.txt
javac --release 17 -encoding UTF-8 -cp "$ANTLR_JAR" -d build/classes @build/main-sources.txt

# Package only the ANTLR Java runtime into the application JAR so `java -jar`
# remains self-contained after the grammar-generated sources are compiled.
pushd build/antlr-runtime >/dev/null
jar xf "$ANTLR_JAR"
popd >/dev/null
jar --create --file build/flask-jinja-compiler.jar --main-class compiler.Main \
  -C build/classes . \
  -C build/antlr-runtime org/antlr/v4/runtime

find src/test/java -name '*.java' -print | LC_ALL=C sort | sed 's/.*/"&"/' > build/test-sources.txt
if [[ -s build/test-sources.txt ]]; then
  javac --release 17 -encoding UTF-8 -cp "build/classes:$ANTLR_JAR" -d build/test-classes @build/test-sources.txt
fi

rm -f build/main-sources.txt build/test-sources.txt
echo "Build completed with ANTLR $ANTLR_VERSION: build/flask-jinja-compiler.jar"
