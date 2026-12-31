#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
bash dawn/compile.sh
python3 dawn/package.py
