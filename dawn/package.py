"""Build only from the pinned JAR. No compiled game or GL stubs enter the distribution."""
from pathlib import Path
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
import hashlib
source=Path('dist/EmberCrypt-3.3.0-Forge-1.20.1.jar')
target=Path('dist/EmberCrypt-3.3.0-Daybreak-Forge-1.20.1.jar')
assert hashlib.sha256(source.read_bytes()).hexdigest()=='cdf07351928b3f300f158f494a32f445d83a4d05420c20c30b68f11554360b70'
classes=Path('build/dawn/classes')
patch={p.relative_to(classes).as_posix():p.read_bytes() for p in classes.rglob('*.class')}
def clients(s):return {'io/embercrypt/client/'+n+'.class' for n in s.split()}
added=clients('Daybreak TideCycle')
assert set(patch)==added|clients('DepthCue WorldGrade MoonVista Lagoon Look FloorTide StormFront Squall Drift')
assert all(b[:4]==b'\xca\xfe\xba\xbe' and b[6:8]==b'\x00\x3d' for b in patch.values())
prefix='assets/embercrypt/shaders/passage/'
for k in 'storm.vert storm.frag squall.frag lagoon.frag world.frag vista.frag depthcue.frag'.split():
    patch[prefix+k]=Path('dawn',prefix,k).read_bytes()
cfg='assets/embercrypt/embercrypt-tides.properties'
with ZipFile(source) as base:
    patch[cfg]=base.read(cfg)+Path('dawn/config.properties').read_bytes()
    assert set(patch)-set(base.namelist())==added
    with ZipFile(target,'w') as out:
        for name in sorted(set(base.namelist())|added):
            value=patch[name] if name in patch else base.read(name)
            out.writestr(ZipInfo(name,(2026,12,31,0,0,0)),value,compress_type=ZIP_DEFLATED)
    with ZipFile(target) as check:
        assert check.testzip() is None and len(check.namelist())==len(base.namelist())+len(added)
        for path in base.namelist():
            if path not in patch:assert check.read(path)==base.read(path),path
print('Verified allowlist, unchanged gameplay & network classes, Java 17, ZIP integrity.')
print(hashlib.sha256(target.read_bytes()).hexdigest(),target)
