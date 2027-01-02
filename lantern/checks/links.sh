#!/usr/bin/env bash
set -euo pipefail
asm=(--add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED --add-exports java.base/jdk.internal.org.objectweb.asm.tree=ALL-UNNAMED)
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main "${asm[@]}" -proc:none -source 17 -target 17 -Xlint:-options -encoding UTF-8 -d "$3" checks/LinkCheck.java
java -Xmx450m -XX:TieredStopAtLevel=1 "${asm[@]}" -cp "$3" LinkCheck "$1" "$2"
