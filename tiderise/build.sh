#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
base=dist/EmberCrypt-3.2.0-TideFix-Forge-1.20.1.jar
dest=dist/EmberCrypt-3.2.0-TideRise-Forge-1.20.1.jar
echo "6ea4cf7a9f791deca3a786f08b6b04a8ecfeebca39696af463fd8c32b4cb1a15  $base" | sha256sum -c -
work=$(mktemp -d dist/.rise.XXXXXXXX)
trap 'rm -rf "$work"' EXIT
# Share the existing logger without modifying the earlier TideFix build.
sed -e 's/3.2.0 TideFix/3.2.0 TideRise/g' -e 's/+LatePass.summary()/+LatePass.summary()+QuayRise.summary()/' tidefix/src/RenderTrace.java > "$work/RenderTrace.java"
grep -q 'QuayRise.summary()' "$work/RenderTrace.java"
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -proc:none -encoding UTF-8 -source 17 -target 17 -Xlint:-options -cp "$base" -d "$work/classes" \
     tiderise/src/QuayRise.java "$work/RenderTrace.java" tiderise/stubs/*.java tidefix/stubs/{FMLPaths,Vec3}.java
python3 - "$base" "$work" <<'PY'
from zipfile import ZipFile, ZIP_DEFLATED, ZipInfo
from pathlib import Path
import sys
base, work = Path(sys.argv[1]), Path(sys.argv[2])
dest = work / 'verified.jar'
changed = {'io/embercrypt/client/' + x + '.class' for x in ['QuayRise','QuayRise$Window','RenderTrace']}
with ZipFile(base) as src, ZipFile(dest, 'w') as out:
    for entry in src.infolist():
        name = entry.filename
        if name in changed:
            b = (work / 'classes' / name).read_bytes()
            if int.from_bytes(b[6:8], 'big') != 61: raise ValueError(name)
            out.writestr(ZipInfo(name,(2026,12,31,0,0,0)), b, compress_type=ZIP_DEFLATED)
        else:
            out.writestr(entry, src.read(name))
with ZipFile(dest) as out, ZipFile(base) as src:
    if out.testzip() or out.namelist() != src.namelist(): raise ValueError('bad jar')
    if {n for n in src.namelist() if out.read(n) != src.read(n)} != changed:
        raise ValueError('unexpected difference')
    print('PASS',len(out.namelist())-len(changed),'other entries identical')
PY
mv "$work/verified.jar" "$dest"
sha256sum "$dest"
