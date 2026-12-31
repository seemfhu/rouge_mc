#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
base=dist/EmberCrypt-3.2.0-TideFix-Forge-1.20.1.jar
jar=dist/EmberCrypt-3.2.0-TideRise-Forge-1.20.1.jar
work=$(mktemp -d .rise-test.XXXXXXXX)
trap 'rm -rf "$work"' EXIT
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -Xlint:-options -cp "$jar" -d "$work" \
    firemage/work/terrain/test/TerrainTest.java tiderise/test/*.java tiderise/stubs/*.java tidefix/stubs/Vec3.java tidefix/stubs/Matrix4f*.java
for test in TerrainTest VerticalEdge CameraHook; do
    java -Xverify:all -cp "$work:$jar" io.embercrypt.client.$test
done
for build in "$base" "$jar"; do
    echo "$build"
    java -cp "$work:$build" io.embercrypt.client.VisibleRise | grep '^fps='
done
