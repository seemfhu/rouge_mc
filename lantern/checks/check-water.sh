#!/usr/bin/env bash
# bash check-water.sh baseline|fixed package.jar compiled-api-directory
set -euo pipefail
mode="${1:?baseline or fixed}"
[[ "$mode" == "baseline" || "$mode" == "fixed" ]] || exit 2
cp="${2:?package.jar}:${3:?compiled-api-directory}"
here="$(cd "$(dirname "$0")" && pwd)"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT
asm=(--add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED
     --add-exports java.base/jdk.internal.org.objectweb.asm.tree=ALL-UNNAMED)
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main \
    -proc:none -source 17 -target 17 -Xlint:-options -encoding UTF-8 "${asm[@]}" \
    -cp "$cp" -d "$tmp" "$here/DiveProjection.java" "$here/WaterCheck.java"
java -XX:TieredStopAtLevel=1 -Xverify:all "${asm[@]}" -cp "$tmp:$cp" io.embercrypt.WaterCheck "$mode"
