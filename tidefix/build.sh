#!/usr/bin/env bash
# Apply the client-only TideFix to the published 3.2.0 artifact.
set -euo pipefail
cd "$(dirname "$0")/.."
base=dist/EmberCrypt-3.2.0-Forge-1.20.1.jar
result=dist/EmberCrypt-3.2.0-TideFix-Forge-1.20.1.jar
echo "9fd339b15b0eb18741c838dbe833afa0728969d6891517d47b97406520a3a270  $base" | sha256sum -c -
work=$(mktemp -d dist/.tidefix.XXXXXXXX)
trap 'rm -rf "$work"' EXIT
mkdir -p "$work/out" "$work/build"
j=(java -XX:TieredStopAtLevel=1)
args=(--add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED --add-exports java.base/jdk.internal.org.objectweb.asm.tree=ALL-UNNAMED)
"${j[@]}" -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -Xlint:-options -source 17 -target 17 -cp "$base" -d "$work/out" tidefix/src/*.java tidefix/stubs/*.java
"${j[@]}" -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 "${args[@]}" -d "$work/build" tidefix/PatchTrace.java tidefix/HearingMixin.java
"${j[@]}" "${args[@]}" -cp "$work/build" PatchTrace "$work/out" "$base"
"${j[@]}" "${args[@]}" -cp "$work/build" HearingMixin "$work/out"
python3 tidefix/package.py "$base" "$work/out" "$work/checked.jar"
mv "$work/checked.jar" "$result"
sha256sum "$result"
