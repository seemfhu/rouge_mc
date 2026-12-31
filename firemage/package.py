from pathlib import Path
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
import hashlib, struct, tomllib, json
base=Path('reference/base.jar')
assert hashlib.sha256(base.read_bytes()).hexdigest()=='cc275af1c66f2896c9b96d2fd3b8259fb2863f0671728beb5ccfd5076b795fb4'
overlay=Path('build/overlay')
target=Path('output/EmberCrypt-3.1.0-Forge-1.20.1.jar')
target.parent.mkdir(exist_ok=True)
with ZipFile(base) as old:
    contents={name:old.read(name) for name in old.namelist() if not name.endswith('/')}
for path in sorted(overlay.rglob('*.class')):
    name=path.relative_to(overlay).as_posix()
    assert name.startswith('io/embercrypt/')
    assert name in contents or Path(name).name.startswith(('Fire','VoyageScreen','VoyageHold'))
    raw=path.read_bytes()
    assert struct.unpack('>H',raw[6:8])[0]==61, name
    contents[name]=raw
for name in ('META-INF/MANIFEST.MF','io/embercrypt/EmberCrypt.class','META-INF/mods.toml'):
    assert b'2.9.1' in contents[name]
    contents[name]=contents[name].replace(b'2.9.1',b'3.1.0')
name='META-INF/mods.toml'
mixins=json.loads(contents['embercrypt.mixins.json'])
mixins['mixins'].append('FireFood')
assert 'io/embercrypt/mixin/FireFood.class' in contents
contents['embercrypt.mixins.json']=(json.dumps(mixins,indent=2)+'\n').encode()
s=contents[name].decode().replace("花港远航","命运织造")
s=s[:s.index("description=")]+"""description='''
右键沉月钥匙或输入 /ember enter，选择法术书挑战五层沉月水城。无书时提供局内基础书。
每获得一张法术或火法祝福累计一点，重复可计，五点可晋升烈焰风暴、爆裂火球或焚天箭雨。
精英提供法术领悟，可保留或分解。J 打开游商、锻造和女神像，风暴可改造为烈焰吐息。
七张基础属性，24 张形态专属，八种共鸣，五种铭刻，四种传说。落雷从敌方上空降下。
B 切换自动探索，E 查看构筑与图鉴，K 暂缓、继续选择或预约战后选择。
兼容铁魔法表现和神化暴击。返航船景需另装 Skywake 0.10.0 与其依赖。
地牢内停用饱食自然回血，保留存档全局死亡保留物品。客户端和服务端需同时升级。
'''
"""+s[s.index('[[dependencies.'):]
assert tomllib.loads(s)['mods'][0]['version']=='3.1.0'
contents[name]=s.encode()
del contents["assets/embercrypt/shaders/passage/sea.glsl"]
contents['README.md']=Path('README.md').read_bytes()
with ZipFile(target,'w') as jar:
    for n,raw in contents.items():
        entry=ZipInfo(n,(2026,12,31,0,0,0))
        entry.external_attr=0o100644<<16
        jar.writestr(entry,raw,compress_type=ZIP_DEFLATED,compresslevel=9)
with ZipFile(target) as jar:
    assert not jar.testzip()
    assert not any(n.startswith(('net/','jdk/','java/','org/','io/redspace/')) for n in jar.namelist())
    assert not any(n.startswith(('dev/skywake/','assets/skywake/','assets/ember_sail/','io/embercrypt/client/sail/')) for n in jar.namelist())
    assert 'assets/embercrypt/shaders/passage/sea.glsl' not in jar.namelist()
    assert len(set(jar.namelist()))==len(jar.namelist())
    print("Verified",len(jar.namelist()),"entries")
digest=hashlib.sha256(target.read_bytes()).hexdigest()
target.with_suffix('.jar.sha256').write_text(digest+'  '+target.name+'\n')
print(digest,target.name)
