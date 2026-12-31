#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export LC_ALL=C.UTF-8
bash voyage/compile.sh
python3 voyage/package.py
jar=build/voyage/EmberCrypt-3.3.0-Forge-1.20.1.jar
cp="$jar:build/voyage/tests:build/voyage/api"
game_test(){
    local main="$1"
    shift
    java -Xmx512m -ea -Xverify:all -XX:TieredStopAtLevel=1 -cp "$cp" "io.embercrypt.$main" "$@"
}
for test in CheckIsle VoyageCheck PortRules client.HarborUiCheck ReportCheck VoyageLedgerCheck client.ReportHudCheck RunCheck FlowCheck; do
    game_test "$test"
done
game_test PortGeometry 400
cp "$jar" dist/
echo 'EmberCrypt 3.3.0 offline checks passed.'
