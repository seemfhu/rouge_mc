#!/usr/bin/env bash
set -euo pipefail
# Check the two archive paths as data. No client/mod classes are loaded.
dir=$(dirname "$0")
tmp=$(mktemp -d "$dir/bytecode.XXXXXX")
trap 'rm -rf "$tmp"' EXIT
asm=()
for pkg in '' .tree .tree.analysis .util; do
    asm+=(--add-exports "java.base/jdk.internal.org.objectweb.asm$pkg=ALL-UNNAMED")
done
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 "${asm[@]}" -d "$tmp" "$dir/CheckBytecode.java"
java "${asm[@]}" -cp "$tmp" CheckBytecode "${1:-dist/EmberCrypt-3.1.0-Forge-1.20.1.jar}" "${2:-dist/EmberCrypt-3.1.0-render.2-Forge-1.20.1.jar}"
