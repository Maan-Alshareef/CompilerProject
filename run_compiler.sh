#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
"$ROOT/build.sh"
cd "$ROOT"
java -jar build/flask-jinja-compiler.jar
