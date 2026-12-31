#!/usr/bin/env bash
# Usage: bash voyage/stats/test/check-report.sh path/to/3.3.0.jar [path/to/api]
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$here/../../.." && pwd)
tmp=$(mktemp -d "$here/.check.XXXXXXXX")
trap 'rm -rf "$tmp"' EXIT
cp="${1:?expected a patched EmberCrypt 3.3 jar}:${2:-$root/api}"
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 \
    -source 17 -target 17 -Xlint:-options -cp "$cp" -d "$tmp" \
    "$root/firemage/work/core/test/RunCheck.java" "$here"/*.java
for c in ReportCheck VoyageLedgerCheck client.ReportHudCheck; do
    java -Xverify:all -XX:TieredStopAtLevel=1 -cp "$tmp:$cp" "io.embercrypt.$c"
done
