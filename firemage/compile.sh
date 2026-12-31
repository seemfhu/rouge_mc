#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
base=../dist/EmberCrypt-3.1.0-render.4-Forge-1.20.1.jar
echo "c8a16ffba89688665095f49c27a52844551d4c4d530c803435bcf305027cb6d2  $base" | sha256sum -c -
rm -rf build/patch build/overlay
mkdir -p build/{patch,overlay}
opts=(--add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED --add-exports java.base/jdk.internal.org.objectweb.asm.tree=ALL-UNNAMED)
javac=(java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8)
"${javac[@]}" "${opts[@]}" -d build/patch work/core/patch/Apply.java work/{stats,gates}/patch/*.java
java "${opts[@]}" -cp build/patch Apply "$base" build/overlay ReportPatch GatesPatch
"${javac[@]}" -source 17 -target 17 -Xlint:-options -cp "build/overlay:$base:source/build/api" -d build/overlay \
  $(find work/{combat,nativefx,ui,stats,gates}/src -name '*.java' | sort) \
  work/core/src/io/embercrypt/Fire{Build,Card,View,Hooks}.java \
  work/voyage/src/io/embercrypt/{VoyageHold,client/VoyageScreen}.java
