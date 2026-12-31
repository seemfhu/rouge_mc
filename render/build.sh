#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export LC_ALL=C.UTF-8
base=dist/EmberCrypt-3.1.0-Forge-1.20.1.jar
echo "be4eac997f4fc1fd8f4323a0251116fc75619708e4062a7bd2326a0cb2b50fe1  $base" | sha256sum -c -
tmp=$(mktemp -d render/build.XXXXXX)
trap 'rm -rf "$tmp"' EXIT
exports=(--add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED --add-exports java.base/jdk.internal.org.objectweb.asm.tree=ALL-UNNAMED)
compiler=(java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8)
"${compiler[@]}" "${exports[@]}" -d "$tmp" render/*Patch.java
"${compiler[@]}" -source 17 -target 17 -Xlint:-options -d "$tmp/stubs" $(find render/stubs -name '*.java')
"${compiler[@]}" -source 17 -target 17 -Xlint:-options -cp "$base:$tmp/stubs" -d "$tmp/overlay" render/src/io/embercrypt/client/*.java
java "${exports[@]}" -cp "$tmp" Patch "$base" "$tmp/overlay"
python3 render/package.py "$base" "$tmp/overlay"
