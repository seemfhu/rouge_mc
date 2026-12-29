"""Reproducible Java 17 offline build. Run from anywhere with Python 3.9+ and JDK 17+."""
from pathlib import Path
from zipfile import ZipFile,ZIP_DEFLATED
import os, subprocess, sys, json, shutil, argparse
cli=argparse.ArgumentParser()
cli.add_argument("--iron-jar",type=Path,help="Use a locally installed Iron spell mod as the compile-time API")
args=cli.parse_args()
iron=args.iron_jar.resolve() if args.iron_jar else None
root=Path(__file__).resolve().parents[1]
os.chdir(root)
out=Path('build')
out.mkdir(exist_ok=True)
if (out/"signatures").exists():shutil.rmtree(out/"signatures")
subprocess.run([sys.executable,'tools/signatures.py'],check=True)
javac=['java','-m','jdk.compiler/com.sun.tools.javac.Main','-source','17','-target','17','-proc:none','-encoding','UTF-8']
for folder in ('api','classes','tests','iron-src','iron-mock'):
    existing=out/folder
    if existing.exists():shutil.rmtree(existing)
    existing.mkdir()
def compile_dir(d,src,cp=None):
    subprocess.run(javac+['-d',str(out/d)]+(['-cp',cp] if cp else [])+[str(p) for p in sorted(Path(src).rglob('*.java'))],check=True)
compile_dir('api','build/signatures')
subprocess.run([sys.executable,'tools/iron_fixtures.py'],check=True)
compile_dir('iron-mock','build/iron-src','build/api')
if iron:
    print('Compiling against the supplied Iron spell API',flush=True)
    compile_dir('classes','src/main/java',os.pathsep.join(['build/api',str(iron)]))
else:
    compile_dir('classes','src/main/java',os.pathsep.join(['build/api','build/iron-mock']))
compile_dir('tests','tests',os.pathsep.join(['build/classes','build/api','build/iron-mock']))
subprocess.run(['java','-Xverify:all','-cp',os.pathsep.join(['build/tests','build/classes','build/api']),'io.embercrypt.RouteTest'],check=True)
for t in ['io.embercrypt.NavigationTest','io.embercrypt.RaidTest','io.embercrypt.ClientTest','io.embercrypt.ReplayTest','io.embercrypt.ExpansionTest','io.embercrypt.TierTest','io.embercrypt.CombatTest','io.embercrypt.AimTest','io.embercrypt.SkillTest','io.embercrypt.RuneTest','io.embercrypt.CriticalTest','io.embercrypt.PickerTest']:
    subprocess.run(['java','-Xverify:all','-cp',os.pathsep.join(['build/tests','build/classes','build/api']),t],check=True)
subprocess.run(['java','-Dtest.iron=true','-Xverify:all','-cp',
    os.pathsep.join(['build/tests','build/classes','build/api','build/iron-mock']),'io.embercrypt.IronTest'],check=True)
artifact=out/'EmberCrypt-0.6.2-Forge-1.20.1.jar'
with ZipFile(artifact,'w',ZIP_DEFLATED,compresslevel=9) as z:
    z.writestr('META-INF/MANIFEST.MF','Manifest-Version: 1.0\r\nImplementation-Title: EmberCrypt\r\nImplementation-Version: 0.6.2\r\nMixinConfigs: embercrypt.mixins.json\r\n\r\n')
    for folder in [out/'classes',Path('src/main/resources')]:
        for p in sorted(folder.rglob('*')):
            if p.is_file():z.write(p,p.relative_to(folder).as_posix())
    for n in ['LICENSE','README.md']:
        if Path(n).exists():z.write(n)
with ZipFile(artifact) as z:
    assert z.testzip()==None
    assert b'version="0.6.2"' in z.read('META-INF/mods.toml')
    assert b'Implementation-Version: 0.6.2' in z.read('META-INF/MANIFEST.MF')
    for name in ['Combat','Weapon','DamageRules','CombatStats','Doctrine','EmberCrypt','SkillBook','IronSchool','IronSchoolHooks','Criticals','Skill','Rune','RuneEffects']:
        assert 'io/embercrypt/'+name+'.class' in z.namelist()
    for name in z.namelist():
        data=z.read(name)
        if name.endswith('.class'):
            assert name.startswith('io/embercrypt/') and int.from_bytes(data[6:8],'big')==61
            if 'io/redspace/ironsspellbooks/' in str(data):assert 'IronSchool' in name
            if '/mixin/' in name:assert b'RuntimeInvisibleAnnotations' in data and b'RuntimeVisibleAnnotations' in data
        if name.endswith(('.json','.mcmeta')):json.loads(data)
    for name in json.loads(z.read('embercrypt.mixins.json'))['client']:
        assert 'io/embercrypt/mixin/'+name+'.class' in z.namelist()
print('Verified',artifact)
