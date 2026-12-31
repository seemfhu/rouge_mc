#!/bin/bash
set -eu
cd "$(dirname "$0")"
work=$(mktemp -d .test.XXXXXXXX)
trap 'rm -rf "$work"' EXIT
jar=$(readlink -f ../../dist/EmberCrypt-3.2.0-TideFix-Forge-1.20.1.jar)
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -Xlint:-options -source 17 -target 17 -cp "$jar" -d "$work" *.java
java -Xverify:all -cp "$work:$jar" io.embercrypt.client.Replay
java -Xverify:all -cp "$work:$jar" io.embercrypt.client.FourthReplay
