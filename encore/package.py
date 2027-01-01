"""Package only the new 1.20.1 classes, shaders and the stand-alone dimension."""
from pathlib import Path
import json,sys,zipfile,hashlib
base=Path('dist/EmberCrypt-3.4.0-Forge-1.20.1.jar')
out=Path("build/encore")
dest=out/'EmberCrypt-3.4.2-Encore-Forge-1.20.1.jar'
assert hashlib.sha256(base.read_bytes()).hexdigest()=='07ba1b80e0a44ea261ab924ea30faad1bc0a3dc4fde7a9deea7ff628f0689dbb'
with zipfile.ZipFile(base) as src:
    payload={n:src.read(n) for n in src.namelist()}
for root in (out/'classes',out/'generated',Path('encore/res')):
    for f in root.rglob('*'):
        if not f.is_file():continue
        key=f.relative_to(root).as_posix()
        assert key not in payload,key
        if key.endswith('.class'):
            assert key.startswith(('io/embercrypt/','dev/embercrypt/encore/')) and int.from_bytes(f.read_bytes()[6:8],'big')==61
        if key.endswith('.json'):json.loads(f.read_bytes())
        payload[key]=f.read_bytes()
payload['assets/embercrypt/encore/stage.rgba']=(out/'preview/data.rgba').read_bytes()
assert len(payload['assets/embercrypt/encore/stage.rgba'])==1048576
k='embercrypt.mixins.json'
j=json.loads(payload[k])
j['client']+=['EncoreCamera','EncoreLens','EncoreMouse','EncoreFrustum']
payload[k]=(json.dumps(j,indent=2)+'\n').encode()
k='META-INF/mods.toml'
payload[k]=payload[k].decode().replace('version="3.4.0"','version="3.4.2"').replace('烬石地牢 · 北市潮音','烬石地牢 · 雨幕安可').replace('沉月水城 · 北市潮音。','输入 /encore 参观雨幕安可，/encore leave 返回。V 切换全景。\n沉月水城 · 北市潮音。').encode()
k='META-INF/MANIFEST.MF'
payload[k]=payload[k].replace(b'Implementation-Version: 3.4.0',b'Implementation-Version: 3.4.2')
with zipfile.ZipFile(dest,'w',compression=zipfile.ZIP_DEFLATED,compresslevel=9) as jar:
    for key,data in payload.items():
        entry=zipfile.ZipInfo(key,(2026,12,31,0,0,0))
        entry.external_attr=0o100644<<16
        jar.writestr(entry,data,compress_type=zipfile.ZIP_DEFLATED,compresslevel=9)
with zipfile.ZipFile(dest) as jar,zipfile.ZipFile(base) as old:
    assert jar.testzip()==None
    assert all(jar.read(n)==old.read(n) for n in old.namelist() if n.endswith('.class'))
    assert all(('io/embercrypt/mixin/'+n+'.class') in jar.namelist() for n in j['client'])
print('Original 3.4.0 class files preserved. No test fixtures included.')
