#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
base=dist/EmberCrypt-3.2.0-Forge-1.20.1.jar
jar=dist/EmberCrypt-3.2.0-TideFix-Forge-1.20.1.jar
work=$(mktemp -d .test.XXXXXXXX)
trap 'rm -rf "$work"' EXIT
bash tidefix/audit.sh "$base" "$jar"
bash tidefix/integration/run.sh
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -Xlint:-options -source 17 -target 17 -cp "$jar" -d "$work" tidefix/stubs/Vec3.java tidefix/tests/ListenTest.java
java -Xverify:all -cp "$work:$jar" io.embercrypt.client.ListenTest
java -Xverify:all -Dembercrypt.traceKeepCameraAudio=true -cp "$work:$jar" io.embercrypt.client.ListenTest
if [[ ${1:-} == --mesa ]]; then
    python3 tidefix/glverify/check.py "$jar"
fi
