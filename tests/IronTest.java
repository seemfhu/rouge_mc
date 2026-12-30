package io.embercrypt;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.capabilities.magic.CooldownInstance;
import net.minecraftforge.common.MinecraftForge;
import static io.embercrypt.CombatTest.*;
import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import io.redspace.ironsspellbooks.entity.spells.firebolt.FireboltProjectile;
import io.redspace.ironsspellbooks.entity.spells.icicle.IcicleProjectile;
import io.redspace.ironsspellbooks.entity.spells.magic_missile.MagicMissileProjectile;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.*;
import java.util.*;

public class IronTest {
    private static IronSchoolHooks school;
    static class Caster extends User{
        float aim;
        public void m_146922_(float value){aim=value;}
    }
    static class ArenaField extends CombatTest.Field{
        List<AbstractMagicProjectile> shots=new ArrayList<>();
        public boolean m_7967_(Entity e){
            var q=(AbstractMagicProjectile)e;
            school.spawned(new EntityJoinLevelEvent(q));shots.add(q);
            return true;
        }
    }
    static DamageSource from(AbstractMagicProjectile q){
        return new DamageSource(){
            public Entity m_7640_(){return q;}
            public Entity m_7639_(){return q.m_19749_();}
        };
    }
    static void checkTracked(AbstractMagicProjectile q,Marked victim,Marked wrong){
        var src=from(q);
        var event=RapidTest.attack(victim,src,4);school.protect(event);
        check(!event.isCanceled()&&RapidTest.rapid(src)&&!RapidTest.answers(src,"bypasses_armor"),"tracked spell hit");
        var other=RapidTest.attack(wrong,src,4);school.protect(other);
        check(other.isCanceled()&&!RapidTest.rapid(src),"no cross-room permission");
    }
    static void projectileTest(Skill s){
        var world=new ArenaField();world.id=RuntimeTest.vault.id;
        var p=new Caster();p.place=world;p.x=.5;p.y=97;p.z=.5;
        var raid=Raid.of(p);var k=raid.kit;var book=raid.skills;var fx=book.effects;
        var run=EmberCrypt.session(world);run.tick(new VaultWorld(world),true,false);
        var magic=MagicData.test;
        magic.busy=false;magic.bonus=0;magic.mana=100;
        int starts=magic.starts;
        k.skill=s;for(Rune rune:Rune.values())k.runes=rune.raise(k.runes);
        var near=world.foe(20,2,0,true);
        var far=world.foe(21,-3,0,true);
        var wrong=world.foe(22,1,1,true);
        book.manual(p,run,k,raid.combat,s.ordinal());
        check(magic.starts==starts+1&&magic.rank==2&&magic.mana==88,"native mastery cost");
        school.aimAtRelease(new SpellOnCastEvent(p,magic.last));
        AbstractMagicProjectile q=switch(s){
            case FIRE -> new FireboltProjectile(world,p);
            case ICE -> new IcicleProjectile(world,p);
            case BLOOD -> new io.redspace.ironsspellbooks.entity.spells.blood_slash.BloodSlashProjectile(world,p);
            case HOLY -> new io.redspace.ironsspellbooks.entity.spells.guiding_bolt.GuidingBoltProjectile(world,p);
            case LIGHTNING -> new io.redspace.ironsspellbooks.entity.spells.ball_lightning.BallLightning(world,p);
            default -> new MagicMissileProjectile(world,p);
        };
        q.setDamage(20);
        check(fx.pending()==0,"only a spawned projectile produces copies");
        world.m_7967_(q);checkTracked(q,near,wrong);
        check(fx.pending()==2,"split and echo scheduled");
        school.impact(new LivingDamageEvent(near,from(q),0));
        school.impact(new LivingDamageEvent(wrong,from(q),20));
        check(p.hp==10&&fx.meter(0)==0,"zero and wrong room");
        var disallowed=new LivingAttackEvent(wrong,from(q),20);
        school.protect(disallowed);check(disallowed.isCanceled(),"no cross-room hits");
        var untracked=new LivingAttackEvent(wrong,from(new FireboltProjectile(world,p)),20);
        school.protect(untracked);check(!untracked.isCanceled()&&!RapidTest.rapid(untracked.getSource()),"unrelated spell untouched");
        school.impact(new LivingDamageEvent(near,from(q),20));
        school.impact(new LivingDamageEvent(near,from(q),20));
        check(fx.pending()==3&&p.hp==11&&fx.meter(0)==(s.ordinal()+1)*100+18,"credit once");
        world.time=1;book.tick(p,run,k,raid.combat);
        var split=world.shots.get(1);checkTracked(split,far,wrong);
        check(split.getClass()==q.getClass()&&split.direction.f_82479_<0,"same family, second target");
        approx(split.getDamage(),11);
        school.impact(new LivingDamageEvent(far,from(split),11));
        world.time=3;book.tick(p,run,k,raid.combat);
        approx(far.damage,12);
        world.time=12;book.tick(p,run,k,raid.combat);
        var echo=world.shots.get(2);checkTracked(echo,near,wrong);
        check(echo.getClass()==q.getClass()&&echo.direction.f_82479_>0,"repeat original");
        approx(echo.getDamage(),9);
        school.impact(new LivingDamageEvent(near,from(echo),9));
        check(fx.pending()==0&&p.hp==11&&magic.starts==starts+1&&magic.mana==88,"no recursion or extra cost");
        if(s==Skill.LIGHTNING){
            world.time=97;
            checkTracked(echo,near,wrong);
        }
        world.time=120;
        var old=new LivingAttackEvent(near,from(echo),9);
        school.protect(old);check(old.isCanceled()&&!RapidTest.rapid(old.getSource()),"expired shot");
    }
    static void rotation(){
        var field=new ArenaField();field.id=RuntimeTest.vault.id;
        var p=new Caster();p.place=field;p.x=.5;p.z=.5;p.y=97;
        var raid=Raid.of(p);var k=raid.kit;var book=raid.skills;var run=EmberCrypt.session(field);
        run.tick(new VaultWorld(field),true,false);
        field.foe(81,3,0,true);
        var magic=MagicData.test;
        var cds=magic.getPlayerCooldowns().getSpellCooldowns();cds.clear();
        magic.busy=false;magic.mana=300;magic.bonus=0;
        book.tick(p,run,k,raid.combat);
        check(k.skill==Skill.FIRE,"Iron first");
        book.reserve(p,k,(1<<8)|4);
        check(k.reserve==null,"no auto heal");
        book.reserve(p,k,2);
        check(k.reserve==null,"reject stale primary");
        book.reserve(p,k,(1<<8)|2);
        check(k.reserve==Skill.ICE,"add reserve");
        k.hunt=true;
        int n=magic.starts;
        var panel=book.tick(p,run,k,raid.combat);
        check(panel.reserve()==Skill.ICE&&magic.starts==n+1&&magic.last.endsWith("firebolt"),"primary cast");
        field.time=4;magic.busy=false;book.tick(p,run,k,raid.combat);
        check(magic.starts==n+1,"8 tick safety");
        field.time=8;book.tick(p,run,k,raid.combat);
        check(magic.starts==n+2&&magic.last.endsWith("icicle"),"reserve cast");
        field.time=16;magic.busy=false;cds.put("irons_spellbooks:firebolt",new CooldownInstance(15));
        book.tick(p,run,k,raid.combat);
        check(magic.starts==n+3&&magic.last.endsWith("icicle"),"skip cooling spell");
        field.time=24;magic.busy=false;cds.clear();magic.veto=true;
        int attempts=magic.attempts;book.tick(p,run,k,raid.combat);
        check(magic.starts==n+3&&magic.attempts==attempts+1,"no double attempt after veto");
        magic.veto=false;field.time=45;magic.mana=0;
        book.reserve(p,k,1<<8);
        check(k.reserve==Skill.SHOCK,"reserve shock");
        book.tick(p,run,k,raid.combat);
        check(k.shock>0&&magic.starts==n+3,"empty mana uses reserve");
        book.select(p,k,1<<8);
        check(k.reserve==Skill.FIRE&&k.skill==Skill.SHOCK,"swap");
        book.reserve(p,k,1);
        check(k.reserve==null,"unpin");
        System.out.println("Pass (Iron API doubles): native priority, dual spell rotation, manual swap, cooldown skip, mana fallback, native veto and healing guard.");
    }
    public static void main(String[] args)throws Exception{
        MinecraftForge.EVENT_BUS=listener->school=(IronSchoolHooks)listener;
        RuntimeTest.main(args);new EmberCrypt();
        check(VaultKeys.CAMERA==295&&VaultKeys.DASH==88&&VaultKeys.REROLL==89,"avoid native spell bindings");
        // Give the tremor eight grounded impact points, with air above the deck.
        var world=new CombatTest.Field(){
            public net.minecraft.world.level.block.state.BlockState m_8055_(net.minecraft.core.BlockPos pos){
                return new net.minecraft.world.level.block.state.BlockState(){
                    public boolean m_60795_(){return pos.m_123342_()!=Arena.Y;}
                };
            }
        };world.id=RuntimeTest.vault.id;
        var p=new Caster();p.place=world;p.x=.5;p.y=97;p.z=.5;
        var raid=Raid.of(p);var k=raid.kit;var book=raid.skills;var combat=raid.combat;
        var run=EmberCrypt.session(world);run.tick(new VaultWorld(world),true,false);
        var magic=MagicData.test;
        check(school!=null&&book.tick(p,run,k,combat).mask()==Skill.NATIVE_MASK,"attached seven spells");
        check(book.tick(p,run,k,combat).status()==Skill.Status.READY,"ready");
        check(k.skill==Skill.FIRE&&k.attuned,"default to native projectile");
        var activeHooks=school;
        check(new IronSchool().tremor(p,6)&&io.redspace.ironsspellbooks.particle.BlastwaveParticleOptions.radius==6&&
                io.redspace.ironsspellbooks.api.util.Utils.tremors==8,"native shock visual");
        school=activeHooks;
        Raid.action(p,new VaultNet.Action(VaultNet.SELECT,1<<8));
        check(k.skill==Skill.SHOCK&&book.tick(p,run,k,combat).skill()==Skill.SHOCK,"manual shock sticks");
        SpellRegistry.miss=true;
        check(new SkillBook().tick(p,run,k,combat).mask()==Skill.NATIVE_MASK,"registry handle fallback");
        SpellRegistry.miss=false;world.time++;
        Raid.action(p,new VaultNet.Action(VaultNet.SELECT,3));
        check(k.skill==Skill.ARCANE,"pick missile");
        world.time++;Raid.action(p,new VaultNet.Action(VaultNet.SELECT,1));
        check(k.skill==Skill.ARCANE,"reject out of date choice");
        world.time++;Raid.action(p,new VaultNet.Action(VaultNet.SELECT,(3<<8)|255));
        check(k.skill==Skill.ARCANE,"reject injected id");
        world.time++;Raid.action(p,new VaultNet.Action(VaultNet.SELECT,3<<8));
        world.time++;Raid.action(p,new VaultNet.Action(VaultNet.CYCLE,0));
        check(k.skill==Skill.FIRE&&!k.automatic,"selected firebolt");
        world.foe(1,2,0,false);world.foe(2,1,1,true);world.foe(3,16,0,true);
        book.manual(p,run,k,combat,1);check(magic.attempts==0,"LOS, room, range");
        var near=world.foe(4,2,0,true);var far=world.foe(5,-9,0,true);
        combat.focus(5,0,++world.time);
        var state=combat.tick(p,run,k);
        check(state.target()==far&&state.stats().focused()&&near.damage==6&&far.damage==0,"focused distant spell and close melee");
        k.magic=1;magic.mana=3;
        book.manual(p,run,k,combat,1);check(magic.attempts==0,"not enough mana");
        magic.mana=100;magic.busy=true;
        book.manual(p,run,k,combat,1);check(magic.attempts==0,"no interrupt");
        magic.busy=false;magic.veto=true;
        book.manual(p,run,k,combat,1);check(magic.attempts==1&&magic.starts==0&&magic.mana==100&&k.shock==0,"veto");
        magic.veto=false;magic.bonus=1;
        book.manual(p,run,k,combat,1);
        check(magic.starts==1&&magic.rank==3&&magic.mana==86&&magic.last.endsWith(":firebolt"),"native cost once + level");
        p.aim=0;school.aimAtRelease(new SpellOnCastEvent(p,magic.last));check(p.aim==90,"re-aim on release");
        p.aim=0;school.aimAtRelease(new SpellOnCastEvent(p,magic.last));check(p.aim==0,"no aim leak");
        magic.busy=false;world.time+=10;
        var cds=magic.getPlayerCooldowns().getSpellCooldowns();cds.put(magic.last,new CooldownInstance(17));
        book.change(p,k,true);check(k.automatic,"auto enabled");
        var panel=book.tick(p,run,k,combat);check(panel.cooldown()==17&&magic.starts==1,"real cooldown gate");
        cds.clear();world.time+=5;book.tick(p,run,k,combat);
        check(magic.starts==2,"auto when ready");
        magic.busy=false;book.change(p,k,false);check(k.skill==Skill.ICE&&!k.automatic,"cycle disables auto");
        book.manual(p,run,k,combat,2);check(magic.starts==2,"switch cannot skip shared recovery");
        world.time+=9;book.manual(p,run,k,combat,2);check(magic.last.endsWith(":icicle"),"ice");
        magic.busy=false;book.change(p,k,false);world.time+=9;
        book.manual(p,run,k,combat,3);check(magic.last.endsWith(":magic_missile"),"arcane");
        magic.busy=false;book.select(p,k,(3<<8)|4);book.change(p,k,true);
        check(!k.automatic&&k.skill==Skill.HEAL,"manual heal only");
        world.time+=9;p.hp=20;book.manual(p,run,k,combat,4);check(magic.starts==4,"skip full HP");
        p.hp=8;book.manual(p,run,k,combat,4);check(magic.starts==5&&magic.last.endsWith(":heal"),"heal");
        magic.busy=false;book.change(p,k,false);
        for(Skill attack:List.of(Skill.FIRE,Skill.ICE,Skill.ARCANE,Skill.BLOOD,Skill.HOLY,Skill.LIGHTNING))projectileTest(attack);
        magic.busy=false;
        System.out.println("Pass (Iron API doubles): six projectile families, tracked cooldown bypass on primary, split and repeat, primary-only impact, target checks, no recursive casts or extra costs.");
        rotation();
        SpellRegistry.test.get("irons_spellbooks:firebolt").enabled=false;
        world.time+=50;book.change(p,k,false);check(k.skill==Skill.ICE,"disabled spell skipped");
        panel=book.tick(p,new Journey(14,Journey.Phase.COMBAT),k,combat);check(panel.rank()==6,"floor scaling");
        var provider=new IronSchool();
        check("配置禁用".equals(provider.unavailable(Skill.FIRE)),"diagnose disabled spell");
        SpellRegistry.test.remove("irons_spellbooks:icicle");
        check("未注册".equals(provider.unavailable(Skill.ICE)),"diagnose missing spell");
        panel=book.tick(p,run,k,combat);check(panel.skill()==Skill.SHOCK&&!panel.automatic(),"spell removed");
        check(panel.status()==Skill.Status.PARTIAL,"partially available");
        world.time++;Raid.action(p,new VaultNet.Action(VaultNet.SELECT,1));
        check(k.skill==Skill.SHOCK,"disabled spell is not selectable");
        SpellRegistry.test.values().forEach(spell->spell.enabled=false);
        world.time+=50;check(book.tick(p,run,k,combat).status()==Skill.Status.EMPTY,"mod loaded but no spells");
        SpellRegistry.test.values().forEach(spell->spell.enabled=true);
        world.time+=50;check(book.tick(p,run,k,combat).expanded(),"configuration recovery");
        var spell=SpellRegistry.test.get("irons_spellbooks:firebolt");
        SpellRegistry.test.put("irons_spellbooks:firebolt",new io.redspace.ironsspellbooks.api.spells.AbstractSpell("irons_spellbooks:firebolt"){
            public boolean isEnabled(){throw new IllegalStateException("fixture: registry not ready");}
        });
        world.time+=50;var retryPanel=book.tick(p,run,k,combat);
        check(!retryPanel.allows(Skill.FIRE)&&retryPanel.allows(Skill.ARCANE)&&retryPanel.status()==Skill.Status.PARTIAL,"isolated failure");
        book.report(p);
        SpellRegistry.test.put("irons_spellbooks:firebolt",spell);
        world.time+=205;check(book.tick(p,run,k,combat).allows(Skill.FIRE),"failed spell recovered");
        System.out.println("Pass (Iron API doubles): diagnostic reasons, isolated API exception and successful retry.");
        System.out.println("Pass (Iron API doubles): direct choice, stale inputs, registry fallback, partial, empty and recovered spell list.");
        System.out.println("Pass (Iron API doubles): seven native spells, veto, mana, native cooldown, range, aim at release, healing, tiers, disabled spell.");
    }
}
