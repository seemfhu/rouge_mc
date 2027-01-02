"""Rebuild from the immutable 3.4.0 distribution. Never bundle the simulated API."""
from pathlib import Path
from zipfile import ZipFile,ZIP_DEFLATED,ZipInfo
import hashlib,sys,struct,re
base,stage,out=map(Path,sys.argv[1:4])
assert hashlib.sha256(base.read_bytes()).hexdigest()=="07ba1b80e0a44ea261ab924ea30faad1bc0a3dc4fde7a9deea7ff628f0689dbb"
assert base.resolve()!=out.resolve()
with ZipFile(base) as z:
    old={p:z.read(p) for p in z.namelist()}
changes={}
for p in stage.rglob("*.class"):
    key=p.relative_to(stage).as_posix()
    assert key.startswith("io/embercrypt/") and not re.search(r'Check|Preview|Shots|Fixture',key),key
    if '/client/' not in key:
        assert re.fullmatch(r'io/embercrypt/(Dive|WaterPrice|LanternPractice(\$.+)?|LanternWave)\.class',key),key
    raw=p.read_bytes()
    assert raw[:4]==b'\xca\xfe\xba\xbe' and int.from_bytes(raw[6:8],"big")==61,key
    changes[key]=raw
for name in ("Dive","WaterPrice","client/HarborUI","client/LanternHud","client/LanternReport","client/LanternInbox","client/FireDesk","client/LanternBook","client/LanternDeck","client/TacticalScreen","client/VoyageScreen","client/LanternDeparture","client/CollectionBook","client/FireReport","client/LanternRoutes"):
    assert "io/embercrypt/"+name+".class" in changes,name
art=Path(__file__).resolve().parent/'resources'
pictures=list(sorted(art.rglob("*.png")))
assert len(pictures)==26
for file in pictures:
    path=file.relative_to(art).as_posix()
    data=file.read_bytes()
    assert data[:8]==b'\x89PNG\r\n\x1a\n' and struct.unpack(">II",data[16:24]) in ((830,464),(412,412))
    assert path.startswith("assets/embercrypt/textures/gui/lantern/") and path not in old
    changes[path]=data
mod="META-INF/mods.toml"
mf="META-INF/MANIFEST.MF"
changes[mod]=old[mod].decode().replace('version="3.4.0"','version="3.5.0"').replace('北市潮音 |','暖灯行旅 |').replace('沉月水城 · 北市潮音。','沉月水城 · 暖灯行旅。E 打开行旅背包，M 查看二至四层航图。').encode()
changes[mf]=old[mf].replace(b'Implementation-Version: 3.4.0',b'Implementation-Version: 3.5.0')
assert all(b'3.5.0' in changes[k] for k in [mod,mf])
out.parent.mkdir(parents=True,exist_ok=True)
with ZipFile(out,"w",ZIP_DEFLATED) as z:
    for key,raw in (old|dict(sorted(changes.items()))).items():
        info=ZipInfo(key,(2027,1,2,0,0,0))
        z.writestr(info,raw,compress_type=ZIP_DEFLATED,compresslevel=9)
with ZipFile(out) as z:
    assert z.testzip() is None and len(set(z.namelist()))==len(z.namelist())
    assert not (set(old)-set(z.namelist()))
    for k,d in old.items():
        if k not in changes:assert z.read(k)==d
    for k,d in changes.items():assert z.read(k)==d
    for k in ["FireBuild","FireView","VaultNet$Water","VaultNet","FireLedger","Raid","Journey"]:
        assert z.read('io/embercrypt/'+k+'.class')==old['io/embercrypt/'+k+'.class']
    print("PASS archive integrity:",len(z.namelist()),"entries,",len(pictures),"textures,",len(changes)-28,"staged classes. Server rules, state and network format retained.")
print(hashlib.sha256(out.read_bytes()).hexdigest(),out.name)
