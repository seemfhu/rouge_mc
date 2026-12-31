from pathlib import Path
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
import hashlib, struct, tomllib
base=Path('reference/base.jar')
assert hashlib.sha256(base.read_bytes()).hexdigest()=='cc275af1c66f2896c9b96d2fd3b8259fb2863f0671728beb5ccfd5076b795fb4'
overlay=Path('build/overlay')
target=Path('output/EmberCrypt-3.0.0-Forge-1.20.1.jar')
target.parent.mkdir(exist_ok=True)
with ZipFile(base) as old:
    contents={name:old.read(name) for name in old.namelist() if not name.endswith('/')}
for path in sorted(overlay.rglob('*.class')):
    name=path.relative_to(overlay).as_posix()
    assert name.startswith('io/embercrypt/')
    assert name in contents or Path(name).name.startswith('Fire')
    raw=path.read_bytes()
    assert struct.unpack('>H',raw[6:8])[0]==61, name
    contents[name]=raw
for name in ('META-INF/MANIFEST.MF','io/embercrypt/EmberCrypt.class','META-INF/mods.toml'):
    assert b'2.9.1' in contents[name]
    contents[name]=contents[name].replace(b'2.9.1',b'3.0.0')
name='META-INF/mods.toml'
s=contents[name].decode().replace("花港远航","火焰法师")
s=s[:s.index("description=")]+"""description='''
右键沉月钥匙或输入 /ember enter，选择法术书挑战五层沉月水城。无书时提供局内基础书。
开局获 30 金，J 键在集市进阶、觉醒或重铸。B 切换自动跑图，E 查看构筑和异常状态。
从火焰箭进阶为烈焰弹幕、爆裂火球、烈焰吐息或焚天箭雨。缺蓝自动切回火焰箭。
20 项专属祝福，6 种独立冷却的共鸣，最多同时携带 3 种。兼容铁魔法法力和神化暴击。
沿用 2.9.1 的五层探索、第四层小码头、风暴首领、无尽挑战和存档全局死亡保留物品。
'''
"""+s[s.index('[[dependencies.'):]
assert tomllib.loads(s)['mods'][0]['version']=='3.0.0'
contents[name]=s.encode()
contents['README.md']=Path('README.md').read_bytes()
with ZipFile(target,'w') as jar:
    for n,raw in contents.items():
        entry=ZipInfo(n,(2026,12,30,0,0,0))
        entry.external_attr=0o100644<<16
        jar.writestr(entry,raw,compress_type=ZIP_DEFLATED,compresslevel=9)
with ZipFile(target) as jar:
    assert not jar.testzip()
    assert not any(n.startswith(('net/','jdk/','java/','org/','io/redspace/')) for n in jar.namelist())
    assert len(set(jar.namelist()))==len(jar.namelist())
    print("Verified",len(jar.namelist()),"entries")
digest=hashlib.sha256(target.read_bytes()).hexdigest()
target.with_suffix('.jar.sha256').write_text(digest+'  '+target.name+'\n')
print(digest,target.name)
