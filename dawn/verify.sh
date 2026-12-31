#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export LC_ALL=C.UTF-8
jar=dist/EmberCrypt-3.3.0-Daybreak-Forge-1.20.1.jar
cp="$PWD/$jar:$PWD/build/dawn/tests:$PWD/build/dawn/api"
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -Xlint:-options -cp "$cp" -d build/dawn/tests \
  dawn/tests/SkyCheck.java voyage/world/test/{CheckIsle,VoyageCheck}.java voyage/harbor/test/{PortRules,PortGeometry}.java voyage/ui/test/HarborUiCheck.java \
  voyage/stats/test/{ReportCheck,VoyageLedgerCheck,ReportHudCheck}.java firemage/work/core/test/{RunCheck,FlowCheck}.java
mkdir -p build/dawn/check/build/test-config
game_test(){
    local main="$1"
    shift
    (cd build/dawn/check && java -Xmx512m -XX:TieredStopAtLevel=1 -ea -Xverify:all -cp "$cp" "io.embercrypt.$main" "$@")
}
for test in client.SkyCheck CheckIsle VoyageCheck PortRules client.HarborUiCheck ReportCheck VoyageLedgerCheck client.ReportHudCheck RunCheck FlowCheck; do
    game_test "$test"
done
game_test PortGeometry 400
python3 dawn/tests/gltest.py "$jar"
