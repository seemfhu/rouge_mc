#!/bin/bash
set -euo pipefail
cp="${1:-build/overlay:reference/base.jar}:source/build/api"
mkdir -p build/tests
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -cp "$cp" -d build/tests work/core/test/*.java
java -XX:TieredStopAtLevel=1 -Xverify:all -cp "build/tests:$cp" io.embercrypt.RunCheck
java -XX:TieredStopAtLevel=1 -Xverify:all -cp "build/tests:$cp" io.embercrypt.FlowCheck
java -XX:TieredStopAtLevel=1 -Xverify:all -cp "build/tests:$cp" io.embercrypt.CastWireCheck
