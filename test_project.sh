#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
"$ROOT/build.sh"
cd "$ROOT"
java -cp "build/classes:build/test-classes:.tools/antlr-4.13.2-complete.jar" compiler.CompilerSmokeTest "$ROOT"
