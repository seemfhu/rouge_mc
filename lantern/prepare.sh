#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export LC_ALL=C.UTF-8
jar="${1:?path to clean main jar, absolute or relative to this folder}"
out="${2:-build}"
echo "07ba1b80e0a44ea261ab924ea30faad1bc0a3dc4fde7a9deea7ff628f0689dbb  $jar"|sha256sum -c -
mkdir -p "$out"/{api,assembler,mod,tests}
asm=(--add-exports java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED --add-exports java.base/jdk.internal.org.objectweb.asm.tree=ALL-UNNAMED)
cc=(java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -Xlint:-options)
"${cc[@]}" "${asm[@]}" -d "$out/assembler" patch/*.java
for src in patch/*.java; do
  java "${asm[@]}" -XX:TieredStopAtLevel=1 -cp "$out/assembler" "$(basename "$src" .java)" "$jar" "$out/mod"
done
