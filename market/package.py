"""Build one deterministic overlay on top of the previously published branch binary."""
from pathlib import Path
from zipfile import ZipFile, ZipInfo, ZIP_DEFLATED
import hashlib
base=Path('dist/EmberCrypt-3.3.0-Daybreak-Forge-1.20.1.jar')
out=Path("build/market/classes")
jar=out.parent/'EmberCrypt-3.4.0-Forge-1.20.1.jar'
with ZipFile(base) as f:
    data={n:f.read(n) for n in f.namelist() if not n.endswith('/')}
original=set(data)
for src in sorted(out.rglob("*")):
    if not src.is_file():continue
    n=src.relative_to(out).as_posix()
    assert n.startswith('io/embercrypt/') and n.endswith('.class'), n
    if n.endswith(".class"):
        assert int.from_bytes(src.read_bytes()[6:8],'big')==61,n
        assert not n.endswith(('Check.class','Patch.class','Bake.class')),n
    data[n]=src.read_bytes()
manifest="META-INF/MANIFEST.MF"
data[manifest]=data[manifest].replace(b"Implementation-Version: 3.3.0",b"Implementation-Version: 3.4.0")
n='META-INF/mods.toml'
info=data[n].decode().replace('version="3.3.0"','version="3.4.0"').replace('海岛奇兵 |','北市潮音 |')
i,j=info.split("'''",2)[::2]
data[n]=(i+"""'''
沉月水城 · 北市潮音。探索长堤和船队，在第四层北市铭刻、重铸、选购共鸣和试法。第五层出征前留意女神像。
右键沉月钥匙，B 自动探索，K 继续选牌，E 构筑，J 附近交互或集市。全局死亡保留物品。
'''"""+j).encode()
assert '北市潮音' in data[n].decode() and b'version="3.4.0"' in data[n] and b"3.4.0" in data[manifest]
assert all(not s.startswith(('net/minecraft','net/minecraftforge','org/spongepowered','java/')) for s in data)
with ZipFile(jar,'w',compression=ZIP_DEFLATED,compresslevel=9) as f:
    for name in [manifest]+sorted(data.keys()-{manifest}):
        z=ZipInfo(name,(2026,12,31,0,0,0));z.external_attr=0o100644<<16
        f.writestr(z,data[name],compress_type=ZIP_DEFLATED,compresslevel=9)
with ZipFile(jar) as f:
    assert f.testzip() is None and original.issubset(f.namelist())
print('PASS archive integrity, full base retained, Java 17 overlay, no fixtures')
print(hashlib.sha256(jar.read_bytes()).hexdigest(),jar.name)
