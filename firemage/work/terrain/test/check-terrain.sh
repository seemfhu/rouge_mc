#!/usr/bin/env bash
set -euo pipefail
d=$(mktemp -d work/terrain/test/check.XXXXXXXX)
trap 'rm -rf "$d"' EXIT
cp="${1:-reference/base.jar}:source/build/api"
src=(work/terrain/test/TerrainTest.java)
if [[ $# == 0 ]]; then src+=(work/terrain/src/io/embercrypt/client/QuayRise.java); fi
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none \
  -source 17 -target 17 -Xlint:-options -encoding UTF-8 -cp "$cp" -d "$d" "${src[@]}"
java -XX:TieredStopAtLevel=1 -Xverify:all -cp "$d:$cp" io.embercrypt.client.TerrainTest
