from pathlib import Path
import sys, zipfile, hashlib, struct
version='3.1.0-render.4'
base, overlay = map(Path,sys.argv[1:3])
out=base.with_name(f'EmberCrypt-{version}-Forge-1.20.1.jar')
with zipfile.ZipFile(base) as jar:
    files={p:jar.read(p) for p in jar.namelist() if not p.endswith('/')}
for path in sorted(overlay.rglob('*.class')):
    rel=path.relative_to(overlay).as_posix()
    assert rel.startswith('io/embercrypt/client/') or rel in {
        'io/embercrypt/PetalPort.class','io/embercrypt/Fleet.class',
        'io/embercrypt/WhiteDyke.class','io/embercrypt/TideGate$Face.class'}
    data=path.read_bytes()
    assert int.from_bytes(data[6:8],'big')==61
    files[rel]=data
for shader in sorted(Path('render/shaders').iterdir()):
    if shader.suffix not in ('.vert','.frag','.glsl') or shader.name=='grade.glsl':continue
    file=shader.name
    files['assets/embercrypt/shaders/passage/'+file]=(Path('render/shaders')/file).read_bytes().replace(
        b'// @moonGrade',Path('render/shaders/grade.glsl').read_bytes())
files['assets/embercrypt/embercrypt-tides.properties']=Path('render/embercrypt-tides.properties').read_bytes()
for path in ('META-INF/MANIFEST.MF','META-INF/mods.toml'):
    files[path]=files[path].replace(b'3.1.0',version.encode()).replace('烬石地牢 · 命运织造'.encode(),'烬石地牢 · 沉月光影 IV'.encode())
files['README.md']=('''# 烬石地牢 3.1.0-render.4 · 沉月光影 IV
本测试包基于 3.1.0，保留原有玩法。请同时替换客户端与服务端旧版。
默认随楼层从黄昏到深夜。Ctrl + F7 切换自动、A、B、C、D，Ctrl + Shift + F7 恢复自动。
客户端自定义动效和色彩可编辑 config/embercrypt-tides.properties，重启后生效。
地牢内 F7 切换建筑光照，Shift + F7 左关右开同屏对比，再按恢复。
F8 切换环境特效，Ctrl + F8 切换光照，Shift + F9 切换水反，F9 切换泛光。
JVM 启动参数 -Dembercrypt.mirrorScale=4 可将水面反射降到 512。
-Dembercrypt.paletteOnly=true 可停用客户端方块贴图细节采样。

''').encode()+files['README.md']
# Verified UTF8 constant in the pinned parent, including the command feedback.
key='io/embercrypt/EmberCrypt.class'
data=bytearray(files[key])
at=data.index(b'3.1.0')
assert data.count(b'3.1.0')==1 and data[at-3]==1
size=struct.unpack_from('>H',data,at-2)[0]
struct.pack_into('>H',data,at-2,size+len(version)-5)
data[at:at+5]=version.encode()
files[key]=data
with zipfile.ZipFile(out,'w') as z:
    for name,data in files.items():
        z.writestr(zipfile.ZipInfo(name,(2026,12,31,0,0,0)),data,compress_type=zipfile.ZIP_DEFLATED,compresslevel=9)
print(hashlib.sha256(out.read_bytes()).hexdigest(),out.name)
