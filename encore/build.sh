#!/usr/bin/env bash
set -eu -o pipefail
cd "$(dirname "$0")/.."
export LC_ALL=C.UTF-8
base=dist/EmberCrypt-3.4.0-Forge-1.20.1.jar
echo "07ba1b80e0a44ea261ab924ea30faad1bc0a3dc4fde7a9deea7ff628f0689dbb  $base" | sha256sum -c -
out=build/encore
rm -rf "$out"
mkdir -p "$out"/{classes,tests,api,preview}
cc=(java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -Xlint:-options)
python3 tools/signatures.py
python3 encore/access_stubs.py
python3 encore/client_stubs.py
"${cc[@]}" -d "$out/api" $(find build/signatures -name '*.java'|sort)
"${cc[@]}" -cp "$out/api:$base" -d "$out/classes" $(find encore/src -name '*.java'|sort)
"${cc[@]}" -cp "$out/classes:$out/api:$base" -d "$out/tests" encore/test/*.java
testjava=(java -XX:TieredStopAtLevel=1 -Xverify:all -ea)
"${testjava[@]}" -cp "$out/tests:$out/classes:$out/api:$base" io.embercrypt.StageCheck --tsv > "$out/layout.tsv"
python3 encore/bake.py "$out/layout.tsv" "$out/preview/data.rgba"
python3 encore/package.py
jar="$out"/EmberCrypt-3.4.1-Encore-Forge-1.20.1.jar
cp="$jar:$out/tests:$out/api"
for test in io.embercrypt.StageCheck io.embercrypt.AccessCheck Sample io.embercrypt.client.EncoreCheck; do
    "${testjava[@]}" -cp "$cp" "$test"
done
if [[ "${1:-}" == --preview ]]; then
    "${testjava[@]}" -cp "$cp" io.embercrypt.client.SceneExport "$out/preview"
    python3 encore/preview.py
fi
cp "$jar" dist/
sha256sum "$jar"
