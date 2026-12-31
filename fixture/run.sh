#!/usr/bin/env bash
set -euo pipefail
# bash run.sh JAR OUTPUT_DIR [RUNS=1] [GATES=0] [check]
# For a compact mirror on supported builds, set MIRROR_SCALE=4 before launching.
dir=$(dirname "$0")
build=$(mktemp -d "$dir/compiled.XXXXXX")
trap 'rm -rf "$build"' EXIT
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -Xlint:-options -classpath "$1" -d "$build" "$dir/Export.java"
java -Xmx512m ${MIRROR_SCALE:+-Dembercrypt.mirrorScale="$MIRROR_SCALE"} -cp "$build:$1" io.embercrypt.client.Export "${@:2}"
