#!/bin/bash
set -euo pipefail
mkdir -p build
rm -rf build/patch build/overlay
mkdir -p build/{patch,overlay}
opts=(--add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED --add-exports java.base/jdk.internal.org.objectweb.asm.tree=ALL-UNNAMED)
javac=(java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8)
"${javac[@]}" "${opts[@]}" -d build/patch work/*/patch/*.java
java -XX:TieredStopAtLevel=1 "${opts[@]}" -cp build/patch Apply reference/base.jar build/overlay UiPatch VoyagePatch GlossPatch
"${javac[@]}" -source 17 -target 17 -cp build/overlay:reference/base.jar:source/build/api -d build/overlay $(find work/*/src -name '*.java')
