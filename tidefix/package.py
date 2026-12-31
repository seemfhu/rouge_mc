"""Only the named client hooks may differ from the pinned gameplay build."""
import json
from pathlib import Path
import sys
from zipfile import ZipFile, ZIP_DEFLATED, ZipInfo

source, classes, dest = map(Path, sys.argv[1:])
prefix = 'io/embercrypt/client/'
def clients(names):
    return {prefix + n + '.class' for n in names.split()}

updated = clients('TideWindow StormFront Squall FloorTide Locks SkywakeFilm PortalSurface Lagoon QuayRise')
added = clients('RenderTrace SoundFocus SoundFocus$Sample StageProbe LatePass') | {'io/embercrypt/mixin/VaultHearing.class'}
mixin = 'embercrypt.mixins.json'

def write_class(dst, name):
    data = (classes / name).read_bytes()
    if data[:4] != bytes.fromhex('cafebabe') or int.from_bytes(data[6:8], 'big') != 61:
        raise ValueError('not Java 17: ' + name)
    dst.writestr(ZipInfo(name, (2026, 12, 31, 0, 0, 0)), data, compress_type=ZIP_DEFLATED)

with ZipFile(source) as src, ZipFile(dest, 'w') as dst:
    cfg = json.loads(src.read(mixin))
    if 'VaultHearing' in cfg['client']:
        raise ValueError('already patched')
    cfg['client'].append('VaultHearing')
    for info in src.infolist():
        name = info.filename
        if name == mixin:
            dst.writestr(info, json.dumps(cfg, indent=2).encode())
        elif name in updated:
            write_class(dst, name)
        else:
            dst.writestr(info, src.read(name))
    for name in sorted(added):
        write_class(dst, name)

with ZipFile(dest) as out, ZipFile(source) as ref:
    original = set(ref.namelist())
    if out.testzip() or len(out.namelist()) != len(original) + len(added) or set(out.namelist()) != original | added:
        raise ValueError('bad jar entries')
    changed = {n for n in original if out.read(n) != ref.read(n)}
    if changed != updated | {mixin} or json.loads(out.read(mixin)) != cfg:
        raise ValueError('unexpected changes: ' + repr(changed))
    print(f'PASS {len(original - changed)} unchanged entries, {len(updated)} client hooks, {len(added)} new classes, client mixin registered')
