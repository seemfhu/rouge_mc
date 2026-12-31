#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export LC_ALL=C.UTF-8
base=dist/EmberCrypt-3.2.0-TideRise-Forge-1.20.1.jar
echo "1907302963751998902beebdac33ecf2044a82b581308eb990a4bf5b313e5c0a  $base" | sha256sum -c -
out=build/voyage
rm -rf "$out"
mkdir -p "$out"/{classes,patch,tests,api}
cc=(java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -Xlint:-options)
asm=(--add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED --add-exports java.base/jdk.internal.org.objectweb.asm.tree=ALL-UNNAMED)
"${cc[@]}" "${asm[@]}" -d "$out/patch" voyage/*/patch/*.java
java "${asm[@]}" -XX:TieredStopAtLevel=1 -cp "$out/patch" VoyagePatch "$base" "$out/classes"
python3 tools/signatures.py
"${cc[@]}" -d "$out/api" $(find build/signatures -name '*.java'|sort)
cp="$out/classes:$out/api:$base"
"${cc[@]}" -cp "$cp" -d "$out/classes" $(find voyage/*/src -name '*.java'|sort)
"${cc[@]}" -cp "$cp" -d "$out/tests" firemage/work/core/test/{RunCheck,FlowCheck}.java voyage/*/test/*.java
java -XX:TieredStopAtLevel=1 -cp "$cp:$out/tests" io.embercrypt.Bake "$out/classes"
