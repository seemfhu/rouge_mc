#!/usr/bin/env bash
# Invoke from firemage/ after building the normal integration.
set -euo pipefail
src="${1:?Supply the local Skywake 0.10.0 jar}"
jar="output/EmberCrypt-3.0.3-Forge-1.20.1.jar"
target="${jar%.jar}-LocalSkywake.jar"
d=$(mktemp -d build/ship-kit.XXXXXXXX)
trap 'rm -rf "$d"' EXIT
opts=()
for part in asm asm.tree asm.commons;do opts+=(--add-exports "java.base/jdk.internal.org.objectweb.$part=ALL-UNNAMED");done
javac=(java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -proc:none)
"${javac[@]}" "${opts[@]}" -d "$d" work/voyage/local/ShipKit.java
"${javac[@]}" -source 17 -target 17 -cp "$jar:source/build/api" -d "$d" work/voyage/local/VoyageLoader.java
java "${opts[@]}" -cp "$d" ShipKit "$jar" "$src" "$d/local.jar" "$d"
mv "$d/local.jar" "$target"
(cd output; sha256sum "$(basename "$target")" > "$(basename "$target").sha256")
echo "$target"
