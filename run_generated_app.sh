#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"
if [[ ! -f output/app.py ]]; then
  echo "Generated application not found. Running compiler first..."
  "$ROOT/run_compiler.sh"
fi
if [[ ! -x .venv/bin/python ]]; then
  python3 -m venv .venv
fi
.venv/bin/python -m pip install -r output/requirements.txt
cd output
../.venv/bin/python app.py
