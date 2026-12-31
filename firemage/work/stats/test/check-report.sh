#!/bin/bash
set -euo pipefail
tmp=$(mktemp -d build/report.XXXXXXXX)
trap 'rm -rf "$tmp"' EXIT
cp="$1:source/build/api"
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -Xlint:-options -cp "$cp" -d "$tmp" work/core/test/RunCheck.java work/stats/test/*.java
for c in ReportCheck client.ReportHudCheck; do
 java -Xverify:all -XX:TieredStopAtLevel=1 -cp "$tmp:$cp" io.embercrypt.$c
done
