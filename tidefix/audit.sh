#!/usr/bin/env bash
set -eu
base="$(cd "$(dirname "$0")" && pwd)"
work=$(mktemp -d .test.XXXXXXXX)
trap 'rm -rf "$work"' EXIT
exports=()
for sub in asm asm.tree asm.tree.analysis; do exports+=("--add-exports=java.base/jdk.internal.org.objectweb.$sub=ALL-UNNAMED"); done
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options "${exports[@]}" -d "$work" "$base/TraceAudit.java"
java -XX:TieredStopAtLevel=1 "${exports[@]}" -cp "$work" TraceAudit "$@"
