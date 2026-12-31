from pathlib import Path
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
import hashlib, struct, tomllib, json
base=Path('reference/base.jar')
assert hashlib.sha256(base.read_bytes()).hexdigest()=='cc275af1c66f2896c9b96d2fd3b8259fb2863f0671728beb5ccfd5076b795fb4'
overlay=Path('build/overlay')
target=Path('output/EmberCrypt-3.0.4-Forge-1.20.1.jar')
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
    contents[name]=contents[name].replace(b'2.9.1',b'3.0.4')
name='META-INF/mods.toml'
mixins=json.loads(contents['embercrypt.mixins.json'])
mixins['mixins'].append('FireFood')
assert 'io/embercrypt/mixin/FireFood.class' in contents
contents['embercrypt.mixins.json']=(json.dumps(mixins,indent=2)+'\n').encode()
s=contents[name].decode().replace("花港远航","火焰法师")
s=s[:s.index("description=")]+"""description='''
右键沉月钥匙或输入 /ember enter，选择法术书挑战五层沉月水城。无书时提供局内基础书。
开局获 30 金，J 键在集市进阶、觉醒或重铸。B 切换自动跑图，E 查看构筑和异常状态。
K 键可暂缓、继续选牌或预约战后选择。地牢内保留满饱食度，停用饱食自然回血。
从火焰箭进阶为烈焰弹幕、爆裂火球、烈焰吐息或焚天箭雨。缺蓝自动切回火焰箭。
安装铁魔法及其动作依赖后，四种进阶形态会同步播放对应的施法动作。
安装铁魔法可启用原生火焰箭、小火球、巨型火球、吐息与连锁闪电显示。
E 键可查实战频率、耗蓝、预计续航与共鸣冷却。地形升降增加离屏缓冲。
通关后在战场上选无尽或返航，返航结算支持 Skywake 0.10.0。
金币与经验从头顶依次上浮。
20 项专属祝福，6 种独立冷却的共鸣，最多同时携带 3 种。兼容铁魔法法力和神化暴击。
沿用 2.9.1 的五层探索、第四层小码头、风暴首领、无尽挑战和存档全局死亡保留物品。
'''
"""+s[s.index('[[dependencies.'):]
assert tomllib.loads(s)['mods'][0]['version']=='3.0.4'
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
