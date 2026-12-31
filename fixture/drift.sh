#!/usr/bin/env bash
set -euo pipefail
dir=$(dirname "$0")
tmp=$(mktemp -d "$dir/flight.XXXXXX")
trap 'rm -rf "$tmp"' EXIT
jar=${1:-dist/EmberCrypt-3.1.0-render.4-Forge-1.20.1.jar}
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -Xlint:-options -cp "$jar" -d "$tmp" "$dir/DriftCheck.java"
java -Xmx512m -Xverify:all ${MIRROR_SCALE:+-Dembercrypt.mirrorScale="$MIRROR_SCALE"} -cp "$tmp:$jar" io.embercrypt.client.DriftCheck "${2:-$tmp}"
