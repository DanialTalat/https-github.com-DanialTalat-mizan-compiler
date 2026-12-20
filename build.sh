#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

echo "[1/4] Generating Phase 1 Lexer with JFlex..."
java -cp "$ROOT/lib/jflex-full-1.9.1.jar:$ROOT/lib/java-cup-11b-runtime.jar" jflex.Main \
  -d "$ROOT/src/main/java/mizan/lexer" \
  "$ROOT/src/main/java/mizan/lexer/Mizan.flex"

echo "[2/4] Generating Phase 2 Parser with CUP..."
java -cp "$ROOT/lib/java-cup-11b.jar:$ROOT/lib/java-cup-11b-runtime.jar" java_cup.Main \
  -destdir "$ROOT/src/main/java/mizan/parser" \
  -parser MizanParser -symbols sym \
  "$ROOT/src/main/java/mizan/parser/Mizan.cup"

echo "[3/4] Compiling Java sources..."
rm -rf "$ROOT/build/classes" "$ROOT/build/test-classes"
mkdir -p "$ROOT/build/classes" "$ROOT/build/test-classes"
CP="$ROOT/lib/java-cup-11b-runtime.jar:$ROOT/lib/javafx-base-21.0.5-win.jar:$ROOT/lib/javafx-graphics-21.0.5-win.jar:$ROOT/lib/javafx-controls-21.0.5-win.jar"
find "$ROOT/src/main/java" -name "*.java" > "$ROOT/build/sources.txt"
javac --release 17 -cp "$CP" -d "$ROOT/build/classes" @"$ROOT/build/sources.txt"
cp "$ROOT/src/main/java/mizan/ui/mizan.css" "$ROOT/build/classes/mizan/ui/mizan.css"
cp "$ROOT/src/main/java/mizan/web/index.html" "$ROOT/build/classes/mizan/web/index.html"

echo "[4/4] Compiling test suite..."
find "$ROOT/src/test/java" -name "*.java" > "$ROOT/build/test-sources.txt"
javac --release 17 -cp "$ROOT/build/classes:$CP" -d "$ROOT/build/test-classes" @"$ROOT/build/test-sources.txt"

echo "Build complete!"
