"""Reproducible Java 17 offline build. Run from anywhere with Python 3.9+ and JDK 17+."""
from pathlib import Path
from zipfile import ZipFile,ZIP_DEFLATED
import os, subprocess, sys, json, shutil
root=Path(__file__).resolve().parents[1]
os.chdir(root)
out=Path('build')
out.mkdir(exist_ok=True)
if (out/"signatures").exists():shutil.rmtree(out/"signatures")
subprocess.run([sys.executable,'tools/signatures.py'],check=True)
javac=['java','-m','jdk.compiler/com.sun.tools.javac.Main','-source','17','-target','17','-proc:none','-encoding','UTF-8']
for folder in ('api','classes','tests'):
    existing=out/folder
    if existing.exists():shutil.rmtree(existing)
    existing.mkdir()
def compile_dir(d,src,cp=None):
    subprocess.run(javac+['-d',str(out/d)]+(['-cp',cp] if cp else [])+[str(p) for p in sorted(Path(src).rglob('*.java'))],check=True)
compile_dir('api','build/signatures')
compile_dir('classes','src/main/java','build/api')
compile_dir('tests','tests',os.pathsep.join(['build/classes','build/api']))
subprocess.run(['java','-Xverify:all','-cp',os.pathsep.join(['build/tests','build/classes','build/api']),'io.embercrypt.RouteTest'],check=True)
for t in ['io.embercrypt.NavigationTest','io.embercrypt.RaidTest','io.embercrypt.ClientTest','io.embercrypt.ReplayTest','io.embercrypt.ExpansionTest','io.embercrypt.TierTest','io.embercrypt.CombatTest','io.embercrypt.AimTest']:
    subprocess.run(['java','-Xverify:all','-cp',os.pathsep.join(['build/tests','build/classes','build/api']),t],check=True)
artifact=out/'EmberCrypt-0.5.0-Forge-1.20.1.jar'
with ZipFile(artifact,'w',ZIP_DEFLATED,compresslevel=9) as z:
    z.writestr('META-INF/MANIFEST.MF','Manifest-Version: 1.0\r\nImplementation-Title: EmberCrypt\r\nImplementation-Version: 0.5.0\r\nMixinConfigs: embercrypt.mixins.json\r\n\r\n')
    for folder in [out/'classes',Path('src/main/resources')]:
        for p in sorted(folder.rglob('*')):
            if p.is_file():z.write(p,p.relative_to(folder).as_posix())
    for n in ['LICENSE','README.md']:
        if Path(n).exists():z.write(n)
with ZipFile(artifact) as z:
    assert z.testzip()==None
    assert b'version="0.5.0"' in z.read('META-INF/mods.toml')
    assert b'Implementation-Version: 0.5.0' in z.read('META-INF/MANIFEST.MF')
    for name in ['Combat','Weapon','DamageRules','CombatStats','Doctrine','EmberCrypt']:
        assert 'io/embercrypt/'+name+'.class' in z.namelist()
    for name in z.namelist():
        data=z.read(name)
        if name.endswith('.class'):
            assert name.startswith('io/embercrypt/') and int.from_bytes(data[6:8],'big')==61
            if '/mixin/' in name:assert b'RuntimeInvisibleAnnotations' in data and b'RuntimeVisibleAnnotations' in data
        if name.endswith(('.json','.mcmeta')):json.loads(data)
    for name in json.loads(z.read('embercrypt.mixins.json'))['client']:
        assert 'io/embercrypt/mixin/'+name+'.class' in z.namelist()
print('Verified',artifact)
