#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export LC_ALL=C.UTF-8
echo "cc275af1c66f2896c9b96d2fd3b8259fb2863f0671728beb5ccfd5076b795fb4  reference/base.jar" | sha256sum -c -
if [[ -d ../tools ]]; then
    mkdir -p source/tools
    cp ../tools/{signatures,*_signatures,iron_fixtures}.py source/tools/
fi
(
    cd source
    rm -rf build/{api,iron,signatures,iron-src}
    mkdir -p build/{api,iron}
    python3 tools/signatures.py
    python3 tools/iron_fixtures.py
    javac=(java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17)
    "${javac[@]}" -d build/api $(find build/signatures -type f -name '*.java'|sort)
    "${javac[@]}" -cp build/api -d build/iron $(find build/iron-src -type f -name '*.java'|sort)
)
bash compile.sh
python3 package.py
jar=output/EmberCrypt-3.2.0-Forge-1.20.1.jar
bash check.sh "$jar"
bash work/gates/test/check-gates.sh "$jar"
bash work/stats/test/check-report.sh "$jar"
bash work/combat/test/check-combat.sh "$jar"
bash work/nativefx/test/check-nativefx.sh "$jar"
bash work/nativefx/test/check-effects.sh "$jar"
bash work/terrain/test/check-terrain.sh "$jar"
for part in mana ui gloss; do bash "work/$part/test/check-$part.sh"; done
bash work/voyage/test/check-voyage.sh "$jar"
bash work/core/test/check-poses.sh "$jar"
echo "Fire mage offline checks passed."
