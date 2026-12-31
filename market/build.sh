#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export LC_ALL=C.UTF-8
base=dist/EmberCrypt-3.3.0-Daybreak-Forge-1.20.1.jar
echo "dfb7c2d66321c5019f50afdf089ab118177ccca2c5436c906e33af768fbd43d3  $base" | sha256sum -c -
out=build/market
rm -rf "$out"
mkdir -p "$out"/{classes,patch,tests,api,check/build/test-config}
cc=(java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -Xlint:-options)
asm=(--add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED --add-exports java.base/jdk.internal.org.objectweb.asm.tree=ALL-UNNAMED)
"${cc[@]}" "${asm[@]}" -d "$out/patch" market/patch/*.java
for patch in ProtocolPatch TidePatch; do
    java "${asm[@]}" -XX:TieredStopAtLevel=1 -cp "$out/patch" "$patch" "$base" "$out/classes"
done
python3 tools/signatures.py
"${cc[@]}" -d "$out/api" $(find build/signatures -name '*.java' | sort)
cp="$out/classes:$out/api:$base"
"${cc[@]}" -cp "$cp" -d "$out/classes" $(find market/src -name '*.java' | sort)
"${cc[@]}" -cp "$cp" -d "$out/tests" dawn/tests/SkyCheck.java firemage/work/core/test/{RunCheck,FlowCheck}.java voyage/*/test/*.java market/test/*.java
python3 market/package.py
jar=$out/EmberCrypt-3.4.0-Forge-1.20.1.jar
cp="$PWD/$jar:$PWD/$out/tests:$PWD/$out/api"
game_test(){
    local main="$1"
    shift
    (cd "$out/check" && java -Xmx512m -ea -Xverify:all -XX:TieredStopAtLevel=1 -cp "$cp" "io.embercrypt.$main" "$@")
}
for test in client.SkyCheck CheckIsle VoyageCheck PortRules client.HarborUiCheck ReportCheck VoyageLedgerCheck client.ReportHudCheck RunCheck FlowCheck client.CardStyleCheck client.MarketUiCheck MarketCheck MarketRouteCheck PracticeCheck CoastCheck TideChoiceCheck GateLessonCheck; do
    game_test "$test"
done
game_test PortGeometry 400
game_test MapCheck 400
cp "$jar" dist/
echo 'EmberCrypt 3.4.0 offline checks passed.'
