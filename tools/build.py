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
def compile_dir(d,src,cp=None,extra=()):
    subprocess.run(javac+['-d',str(out/d)]+(['-cp',cp] if cp else [])+[str(p) for p in sorted(Path(src).rglob('*.java'))]+list(extra),check=True)
subprocess.run([sys.executable,'tools/art.py'],check=True)
compile_dir('api','build/signatures')
subprocess.run([sys.executable,'tools/iron_fixtures.py'],check=True)
compile_dir('iron-mock','build/iron-src','build/api')
if iron:
    print('Compiling against the supplied Iron spell API',flush=True)
    compile_dir('classes','src/main/java',os.pathsep.join(['build/api',str(iron)]))
else:
    compile_dir('classes','src/main/java',os.pathsep.join(['build/api','build/iron-mock']))
# Run the real callback against a test-only damage source. This does not test Mixin weaving.
probe=out/'tests'/'DamageSource.java'
source=(out/'signatures/net/minecraft/world/damagesource/DamageSource.java').read_text()
probe.write_text(source.replace('class DamageSource {','class DamageSource extends io.embercrypt.mixin.VaultHit {'))
compile_dir('tests','tests',os.pathsep.join(['build/classes','build/api','build/iron-mock']),[str(probe)])
probe.unlink()
subprocess.run(['java','-Xverify:all','-cp',os.pathsep.join(['build/tests','build/classes','build/api']),'io.embercrypt.RouteTest'],check=True)
for t in ['io.embercrypt.CombatImpactTest','io.embercrypt.client.ImpactShakeTest','io.embercrypt.ResonanceTest','io.embercrypt.ActionFXBridgeTest','io.embercrypt.ResonanceFXTest','io.embercrypt.client.ResonanceHudTest','io.embercrypt.HarvestEconomyTest','io.embercrypt.client.HarvestTest','io.embercrypt.PassageTest','io.embercrypt.client.TacticalFlowTest','io.embercrypt.WardrobeTest','io.embercrypt.client.GroundSightTest','io.embercrypt.client.TacticalScreenTest','io.embercrypt.AwakeningTest','io.embercrypt.client.WaterStyleTest','io.embercrypt.WaterSquadTest','io.embercrypt.client.WaterDodgeTest','io.embercrypt.client.WaterHudTest','io.embercrypt.WaterRunTest','io.embercrypt.BlessingCritTest','io.embercrypt.CritTraceTest','io.embercrypt.LoadoutTest','io.embercrypt.client.WaterRouteTest','io.embercrypt.client.SkywakeFilmTest','io.embercrypt.client.HomecomingTest','io.embercrypt.client.TideTest','io.embercrypt.client.BloomTest','io.embercrypt.client.LagoonTest','io.embercrypt.client.DepthCueTest','io.embercrypt.client.PlayerContourTest','io.embercrypt.client.VistaTest','io.embercrypt.client.QuayRiseTest','io.embercrypt.client.LightBakeTest','io.embercrypt.SpellLightTest','io.embercrypt.client.SpellLightsTest','io.embercrypt.AtlasTest','io.embercrypt.MoonTest','io.embercrypt.MoonBattleTest','io.embercrypt.MoonRewardTest','io.embercrypt.MoonClientTest','io.embercrypt.CausewayTest','io.embercrypt.AtlasWalkTest','io.embercrypt.client.AtlasHudTest','io.embercrypt.EncounterTest','io.embercrypt.WildPatternsTest','io.embercrypt.FaunaTest','io.embercrypt.FieldGuideTest','io.embercrypt.ThreatHudTest','io.embercrypt.FoeMotionTest','io.embercrypt.ArtTest','io.embercrypt.NavigationTest','io.embercrypt.RaidTest','io.embercrypt.ClientTest','io.embercrypt.ReplayTest','io.embercrypt.ExpansionTest','io.embercrypt.RewardsTest','io.embercrypt.client.PickupTest','io.embercrypt.TierTest','io.embercrypt.ReliefTest','io.embercrypt.CombatTest','io.embercrypt.AimTest','io.embercrypt.SkillTest','io.embercrypt.RuneTest','io.embercrypt.CriticalTest','io.embercrypt.PickerTest','io.embercrypt.BookTest','io.embercrypt.RapidTest','io.embercrypt.SigilTest','io.embercrypt.FormationTest','io.embercrypt.FusionTest','io.embercrypt.RefitTest','io.embercrypt.StudyTest','io.embercrypt.BuildTest','io.embercrypt.PathHudTest','io.embercrypt.SpecDraftTest','io.embercrypt.SpecCombatTest','io.embercrypt.SpecHudTest','io.embercrypt.PassiveTest','io.embercrypt.FormationBookTest']:
    subprocess.run(['java','-Xverify:all','-cp',os.pathsep.join(['build/tests','build/classes','build/api','src/main/resources']),t],check=True)
for t in ['io.embercrypt.ResonanceFXTest','io.embercrypt.IronResonanceTest','io.embercrypt.SpellGearTest','io.embercrypt.IronTest','io.embercrypt.FormationIronTest','io.embercrypt.SpecIronTest','io.embercrypt.IronLightningTest','io.embercrypt.IronAccentTest','io.embercrypt.DepartureTest','io.embercrypt.EndlessTest','io.embercrypt.SpellLightTest']:
    subprocess.run(['java','-Dtest.iron=true','-Xverify:all','-cp',
        os.pathsep.join(['build/tests','build/classes','build/api','build/iron-mock']),t],check=True)
artifact=out/'EmberCrypt-2.6.1-Forge-1.20.1.jar'
with ZipFile(artifact,'w',ZIP_DEFLATED,compresslevel=9) as z:
    z.writestr('META-INF/MANIFEST.MF','Manifest-Version: 1.0\r\nImplementation-Title: EmberCrypt\r\nImplementation-Version: 2.6.1\r\nMixinConfigs: embercrypt.mixins.json\r\n\r\n')
    for folder in [out/'classes',Path('src/main/resources'),out/'art']:
        for p in sorted(folder.rglob('*')):
            if p.is_file():z.write(p,p.relative_to(folder).as_posix())
    for n in ['LICENSE','README.md']:
        if Path(n).exists():z.write(n)
with ZipFile(artifact) as z:
    import art
    assert z.testzip()==None
    art.audit(z)
    assert b'version="2.6.1"' in z.read('META-INF/mods.toml')
    assert b'Implementation-Version: 2.6.1' in z.read('META-INF/MANIFEST.MF')
    for shader in ['vista.vert','vista.frag','silhouette.vert','silhouette.frag','contour.vert','contour.frag','pass.vert','pass.frag','bloom.frag','lagoon.vert','lagoon.frag','depthcue.vert','depthcue.frag','sight.vert','sight.frag','sea.glsl','clouds.glsl']:
        assert len(z.read('assets/embercrypt/shaders/passage/'+shader))>=100
    assert not any(n.startswith(('assets/skywake/','dev/skywake/','org/lwjgl/','net/')) for n in z.namelist())
    for name in ['Endless','TidePrize','client/PlayerContour','client/MoonVista','client/QuayRise','SpellFlash','VaultNet$Lights','VaultNet$LightRay','client/SpellLights','CombatImpact','VaultNet$ImpactCue','client/ImpactShake','client/ShakeSettings','Resonance','ResonanceCombat','ResonanceFX','IronSchoolResonanceFX','api/ActionFXBridge','client/Harvest','Tactics','Departure','Preview','MoonKey','Wardrobe','client/GroundSight','client/TacticalScreen','client/TacticalFlow','Loadout','Dive','Awakening','Blessings','client/WaterHud','client/WaterDodge','Reforge','client/ForgePanel','Moon','MoonCity','MoonParty','client/MoonHud','client/MoonTravel','Rewards','client/Spoils','client/PickupHud','client/LootArc','Spec','client/Crests','client/SpecPanel','Passage','client/FloorTide','client/PortalSurface','client/VaultBloom','client/Lagoon','client/LagoonMap','client/DepthCue','client/ShadeField','client/SkywakeFilm','Atlas','Causeways','client/AtlasHud','Discipline','Study','client/PathPanel','Terraces','Ground','Spans','Contours','Encounter','client/ThreatHud','Battle','Patterns','FoeMotion','Bestiary','Visitor','Scout','client/FieldGuide','Atelier','VaultBlocks','VaultBlocks$Mosaic','client/VaultAir','Combat','Weapon','Fusion','Formation','FormationEffects','IronSchoolAccents','IronSchoolChain','IronSchoolEntities','Sigil','IronSchoolTremor','DungeonHit','DamageRules','CombatStats','Doctrine','EmberCrypt','SkillBook','IronSchool','IronSchoolHooks','Criticals','Skill','Rune','RuneEffects','NumberRules','Elements','RelicSet','client/RelicPanel','client/CollectionBook']:
        assert 'io/embercrypt/'+name+'.class' in z.namelist()
    rules=json.loads(z.read('embercrypt-elements.json'))
    keys=[s for row in rules.values() for s in row]
    assert len(rules)==13 and len(keys)==len(set(keys))
    assert {'irons_spellbooks:fire_magic','irons_spellbooks:fire_field','#minecraft:is_fire'}<=set(rules['FIRE'])
    for key,kind in [('flame','FIRE'),('frost','FROST'),('arcane','ENDER'),('shock','LIGHTNING'),('blood','BLOOD'),('holy','HOLY'),('nature','NATURE')]:
        assert 'embercrypt:'+key in rules[kind]
        assert 'data/embercrypt/damage_type/'+key+'.json' in z.namelist()
    assert z.read('assets/embercrypt/textures/gui/relics.png')[16:24]==bytes([0,0,0,128,0,0,0,96])
    assert b'summon minecraft:block_display' not in z.read('io/embercrypt/VaultWorld.class')
    for name in z.namelist():
        data=z.read(name)
        if name.endswith('.class'):
            assert name.startswith('io/embercrypt/') and int.from_bytes(data[6:8],'big')==61
            if 'io/redspace/ironsspellbooks/' in str(data):assert 'IronSchool' in name
            if '/mixin/' in name:assert b'RuntimeInvisibleAnnotations' in data and b'RuntimeVisibleAnnotations' in data
        if name.endswith(('.json','.mcmeta')):json.loads(data)
    mixins=json.loads(z.read('embercrypt.mixins.json'))
    assert {'VaultHit','VaultWear','VaultInventory','ApothicRoll','ImpactCrit'}<=set(mixins['mixins'])
    for name,signature in [('ApothicRoll',b'apothCriticalStrike(Lnet/minecraftforge/event/entity/living/LivingHurtEvent;)V'),
                           ('ImpactCrit',b'queueHit(Lnet/minecraftforge/event/entity/living/LivingDamageEvent;F)V')]:
        hook=z.read('io/embercrypt/mixin/'+name+'.class')
        assert b'Lorg/spongepowered/asm/mixin/Pseudo;' in hook and signature in hook
    assert b'm_41622_(ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V' in z.read('io/embercrypt/mixin/VaultWear.class')
    assert b'm_269533_(Lnet/minecraft/tags/TagKey;)Z' in z.read('io/embercrypt/mixin/VaultHit.class')
    assert not any(n.startswith('data/minecraft/tags/damage_type/') for n in z.namelist())
    assert 'VaultChunkOffset' in mixins['client']
    for name in mixins['mixins']+mixins['client']:
        assert 'io/embercrypt/mixin/'+name+'.class' in z.namelist()
print('Verified',artifact)
