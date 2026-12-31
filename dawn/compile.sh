#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export LC_ALL=C.UTF-8
base=dist/EmberCrypt-3.3.0-Forge-1.20.1.jar
echo "cdf07351928b3f300f158f494a32f445d83a4d05420c20c30b68f11554360b70  $base" | sha256sum -c -
out=build/dawn
rm -rf "$out"
mkdir -p "$out"/{classes,api,patch,tests}
j=(java -XX:TieredStopAtLevel=1)
cc=("${j[@]}" -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -Xlint:-options)
asm=(--add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED --add-exports java.base/jdk.internal.org.objectweb.asm.tree=ALL-UNNAMED)
python3 tools/signatures.py
"${cc[@]}" -d "$out/api" $(find build/signatures -name '*.java'|sort)
"${cc[@]}" "${asm[@]}" -d "$out/patch" dawn/patch/*.java
"${j[@]}" "${asm[@]}" -cp "$out/patch" CloudbreakPatch "$base" "$out/classes"
"${cc[@]}" -cp "$out/api:$base" -d "$out/classes" dawn/src/*.java
