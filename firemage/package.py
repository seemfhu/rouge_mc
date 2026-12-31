from pathlib import Path
from zipfile import ZipFile,ZipInfo,ZIP_DEFLATED
import hashlib,tomllib
base=Path('../dist/EmberCrypt-3.1.0-render.4-Forge-1.20.1.jar')
assert hashlib.sha256(base.read_bytes()).hexdigest()=='c8a16ffba89688665095f49c27a52844551d4c4d530c803435bcf305027cb6d2'
target=Path('output/EmberCrypt-3.2.0-Forge-1.20.1.jar')
target.parent.mkdir(exist_ok=True)
with ZipFile(base) as z: original={n:z.read(n) for n in z.namelist() if not n.endswith('/')}
files=original.copy()
overlay=Path('build/overlay')
for path in sorted(overlay.rglob('*.class')):
    name=path.relative_to(overlay).as_posix()
    assert name.startswith('io/embercrypt/') and (name in original or path.name.startswith(('Fire','VoyageScreen')))
    raw=path.read_bytes()
    assert int.from_bytes(raw[6:8],'big')==61
    files[name]=raw
for n in ('META-INF/MANIFEST.MF','META-INF/mods.toml'):
    files[n]=files[n].replace(b'3.1.0-render.4',b'3.2.0').replace(b'3.1.0',b'3.2.0')
assert b'3.1.0-render.4' not in files['io/embercrypt/EmberCrypt.class']
n='META-INF/mods.toml'
cfg=files[n].decode().replace('沉月光影 IV','聚聚爆')
cfg=cfg[:cfg.index('description=')]+"""description='''
沉月水城 · 聚聚爆。爆裂火球在头顶蓄力，女神祈愿可将其他专属转为单次重击并牵引敌群。
实时分区战报与返航结算，第四层精英挑战和离开由玩家选择。继承沉月光影 IV。
右键沉月钥匙，B 自动探索，K 继续选牌，E 构筑，J 集市。存档全局死亡保留物品。
'''
"""+cfg[cfg.index('[[dependencies.'):]
assert tomllib.loads(cfg)['mods'][0]['version']=='3.2.0'
files[n]=cfg.encode()
files['README.md']=Path('README.md').read_bytes()
assert not any(n.startswith(('net/','org/','dev/skywake','jdk/','io/redspace/')) for n in files)
for n,raw in original.items():
    if n.startswith('assets/') or any(('/'+s) in n for s in ('Storm','Drift','Locks','MoonGate','Lagoon')):
        assert files[n]==raw,n
with ZipFile(target,'w') as z:
    for n,raw in files.items():
        info=ZipInfo(n,(2026,12,31,0,0,0));info.external_attr=0o100644<<16
        z.writestr(info,raw,compress_type=ZIP_DEFLATED,compresslevel=9)
with ZipFile(target) as z:assert z.testzip() is None
digest=hashlib.sha256(target.read_bytes()).hexdigest()
target.with_suffix('.jar.sha256').write_text(digest+'  '+target.name+'\n')
print('Verified render.4 assets, Java 17 overlay,',len(files),'entries')
print(digest,target.name)
