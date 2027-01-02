#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export LC_ALL=C.UTF-8
base=$(realpath "${1:-../dist/EmberCrypt-3.4.0-Forge-1.20.1.jar}")
mkdir -p build
out=$(mktemp -d "$PWD/build/run-XXXXXX")
jar="$out/EmberCrypt-3.5.0-Forge-1.20.1.jar"
echo "$out" > build/current.txt
bash prepare.sh "$base" "$out"
cc=(java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -Xlint:-options)
python3 tools/signatures.py
find build/signatures -name '*.java'|sort > "$out/api.list"
"${cc[@]}" -d "$out/api" @"$out/api.list"
find src -name '*.java'|sort > "$out/mod.list"
"${cc[@]}" -cp "$out/mod:$base:$out/api" -d "$out/mod" @"$out/mod.list"
python3 package.py "$base" "$out/mod" "$jar"
find checks -name '*.java' ! -name 'WaterCheck.java' ! -name 'LinkCheck.java' ! -name 'DiveProjection.java'|sort > "$out/tests.list"
"${cc[@]}" -cp "$jar:$out/api" -d "$out/tests" @"$out/tests.list"
mkdir -p "$out/check/build/test-config" "$out/preview"
check(){
    local test="$1"
    shift
    (cd "$out/check" && java -ea -Xmx600m -Xverify:all -XX:TieredStopAtLevel=1 -Djava.awt.headless=true -cp "$out/tests:$jar:$out/api" io.embercrypt."$test" "$@")
}
echo 'Original 3.4.0 and patched 3.5.0'
bash checks/check-water.sh baseline "$base" "$out/api"
bash checks/check-water.sh fixed "$jar" "$out/api"
bash checks/links.sh "$base" "$jar" "$out/tests"
check client.Sprites 48
for t in client.TravelShots client.SailShots client.BookShots client.TradeShots;do check "$t" "$out/preview";done
python3 - "$out/preview" <<'PY'
import sys
from pathlib import Path
p=Path(sys.argv[1])
for i in range(1,33):
 files=list(p.glob(f'{i:02}-*.png'))
 assert len(files)==1 and files[0].stat().st_size>8000 and files[0].with_suffix(".txt").stat().st_size>0,(i,files)
print("PASS 32 numbered GUI previews")
PY
for t in client.SailCheck client.ChartCheck PracticeParity client.LanternLayoutCheck client.LanternInputCheck client.LanternStateCheck client.MarketScaleCheck client.MarketUiCheck client.HarborUiCheck client.ReportHudCheck ReportCheck LiveCheck VoyageLedgerCheck MarketCheck MarketRouteCheck PortRules PracticeCheck VoyageCheck RunCheck;do check "$t";done
check PortGeometry 100
check MapCheck 100
echo "$out" > build/last.txt
sha256sum "$jar"
