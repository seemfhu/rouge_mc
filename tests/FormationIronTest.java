package io.embercrypt;

import java.util.*;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import io.redspace.ironsspellbooks.entity.spells.ChainLightning;
import io.redspace.ironsspellbooks.entity.spells.comet.Comet;
import io.redspace.ironsspellbooks.entity.spells.fire_arrow.FireArrowProjectile;
import io.redspace.ironsspellbooks.entity.spells.firebolt.FireboltProjectile;
import io.redspace.ironsspellbooks.entity.spells.ice_block.IceBlockProjectile;
import io.redspace.ironsspellbooks.entity.spells.magic_arrow.MagicArrowProjectile;
import io.redspace.ironsspellbooks.entity.spells.poison_arrow.PoisonArrow;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import static io.embercrypt.CombatTest.*;
import static io.embercrypt.Formation.*;
import static java.lang.Math.*;

/** Exercise the production scheduler and optional adapter with a recording Forge world. */
public class FormationIronTest {
    static IronSchoolHooks listener;
    static class ArenaField extends Field {
        final List<AbstractMagicProjectile> shots=new ArrayList<>();
        public boolean m_7967_(Entity e){
            if(reject)return false;
            var q=(AbstractMagicProjectile)e;
            var event=new EntityJoinLevelEvent(q);
            listener.reload(event);check(!event.isCanceled(),"new entity registered before insertion");
            listener.spawned(event);shots.add(q);return true;
        }
        void expire(){
            var end=new TickEvent.LevelTickEvent();end.phase=TickEvent.Phase.END;end.level=this;
            listener.expire(end);
        }
    }
    static class Guard extends Marked {
        Guard(ArenaField field,int id,double x){super(id,x,0,true);world=field;field.guards.add(this);}
        public double m_20188_(){return 98.6;}
        public float m_21223_(){return id==2?3:15;}
    }
    static class Scene {
        final ArenaField world=new ArenaField();
        final User p=new User(){
            public int m_19879_(){return 89;}
            public double m_20188_(){return 98.65;}
        };
        final MagicSchool bridge=SkillBook.provider();
        final Kit kit;
        final Journey run;
        final RuneEffects fx;
        final Guard close,far;
        final Marked wrong;
        Scene(double nearX,double farX,Formation... equipped){
            world.id=RuntimeTest.vault.id;
            p.place=world;p.x=p.z=.5;p.y=97;
            var raid=Raid.of(p);
            kit=raid.kit;fx=raid.skills.effects;
            run=EmberCrypt.session(world);run.tick(new VaultWorld(world),true,false);
            close=new Guard(world,1,nearX);far=new Guard(world,2,farX);
            wrong=world.foe(3,2,1,true);
            kit.runes=0;
            for(Formation f:equipped)kit.formations=f.raise(kit.formations);
        }
        void tick(long time){
            int before=world.shots.size();
            world.time=time;fx.tick(p,run,kit,bridge);world.expire();
            check(world.shots.size()-before<=4,"burst budget");
        }
        void idle(){
            var magic=MagicData.test;
            check(fx.stars.pending()==0&&fx.pending()==0&&p.hp==10&&magic.starts==0&&magic.attempts==0
                &&magic.busy&&magic.mana==0,"no recursive effects, cast or extra charge");
        }
        void finish(){
            idle();
            world.time+=70;world.expire();
            for(var q:world.shots){
                check(q.removed,"timed cleanup");
                var reload=new EntityJoinLevelEvent(q);listener.reload(reload);
                check(reload.isCanceled(),"orphan removed before first tick");
            }
        }
    }

    static void pair(Set<String> families,Formation first,Formation second,int expected){
        var scene=new Scene(3,11,first,second);
        var world=scene.world;var p=scene.p;var run=scene.run;var k=scene.kit;
        var close=scene.close;var far=scene.far;var wrong=scene.wrong;
        var stars=scene.fx.stars;
        stars.release(p,run,k,1);stars.impact(p,run,k,close);
        stars.kill(p,run,k,close);
        for(int i=0;i<3;i++)stars.strike(p,run,k,close);
        for(int i=0;i<14;i++){
            scene.tick(i);
            if(first==LANCE&&i==0)check(world.shots.size()==2&&world.shots.stream()
                .anyMatch(q->q.getClass().getSimpleName().equals("BloodSlashProjectile")),"automatic blade without a dash");
            if(first==LANCE&&i==4)check(world.shots.size()==3&&world.shots.get(2) instanceof ChainLightning,"delayed thunder");
        }
        check(world.shots.size()==expected,first+" and "+second+" scheduled "+world.shots.size());
        var ice=new ArrayList<Double>();
        for(var shot:world.shots){
            String name=shot.getClass().getSimpleName();families.add(name);
            check(shot.m_19749_()==p&&shot.getDamage()>0&&!shot.removed,"owner and power "+name);
            var src=IronTest.from(shot);
            var hit=RapidTest.attack(close,src,4);listener.protect(hit);
            check(!hit.isCanceled()&&RapidTest.rapid(src),"independent damage "+name);
            listener.impact(new LivingDamageEvent(close,src,4));
            hit=RapidTest.attack(wrong,src,4);listener.protect(hit);
            check(hit.isCanceled()&&!RapidTest.rapid(src),"wrong room");
            if(shot instanceof ChainLightning chain){
                check(chain.maxConnections==3&&chain.maxConnectionsPerWave==1&&chain.range==5,"bounded arcs");
                continue;
            }
            var v=shot.direction;
            double speed=sqrt(pow(v.f_82479_,2)+pow(v.f_82480_,2)+pow(v.f_82481_,2));
            check(shot.noGravity&&speed>.75&&speed<=2.26,"actual motion "+name);
            switch(name){
                case "LightningLanceProjectile" -> {approx((float)speed,2.25f);check(v.f_82479_>0,"lance");}
                case "Comet" -> check(shot.y>103&&v.f_82480_<0&&shot.radius==2.5f,"comet from above");
                case "SmallMagicArrow" -> check(shot.y>102&&v.f_82480_<0,"arrow descent");
                case "GuidingBoltProjectile" -> check(shot.tracking==far,"weakest target");
                case "MagicArrowProjectile" -> check(shot.x==3&&v.f_82479_>0,"origin at kill site");
                case "IcicleProjectile" -> ice.add(shot.z);
            }
        }
        if(first==WINGS)check(ice.size()==2&&(ice.get(0)-p.z)*(ice.get(1)-p.z)<0,"wing crossfire");
        scene.finish();
    }

    static void runes(){
        // Opposite sides of the player, four blocks apart. Only the secondary target lies to the left.
        var s=new Scene(-1.05,2.95,LANCE);
        s.kit.runes=Rune.ECHO.raise(Rune.CHAIN.raise(Rune.SPLIT.raise(0)));
        var shots=s.world.shots;
        s.tick(0);
        check(shots.size()==1,"one root lance");
        var root=shots.get(0);
        check(root.getClass().getSimpleName().equals("LightningLanceProjectile")&&root.direction.f_82479_>0,"aim at far guard");
        approx(root.getDamage(),8);
        listener.impact(new LivingDamageEvent(s.far,IronTest.from(root),0));
        listener.impact(new LivingDamageEvent(s.wrong,IronTest.from(root),8));
        s.tick(1);
        check(shots.size()==2,"one split on next tick");
        var split=shots.get(1);
        check(split.getClass()==root.getClass()&&split.direction.f_82479_<0&&split.m_19749_()==s.p,"same-family split on other guard");
        approx(split.getDamage(),8*.55f);
        listener.impact(new LivingDamageEvent(s.close,IronTest.from(split),split.getDamage()));
        // A piercing projectile may report multiple damage events. Only its first real hit can arc.
        listener.impact(new LivingDamageEvent(s.far,IronTest.from(root),8));
        listener.impact(new LivingDamageEvent(s.far,IronTest.from(root),8));
        for(int i=2;i<=3;i++)s.tick(i);
        approx(s.close.damage,0);approx(s.far.damage,0);
        s.tick(4);
        approx(s.close.damage,8*.60f);approx(s.far.damage,0);
        for(int i=5;i<12;i++)s.tick(i);
        check(shots.size()==2,"no early echo or recursive split");
        s.tick(12);
        check(shots.size()==3,"one echo after 12 ticks");
        var echo=shots.get(2);
        check(echo.getClass()==root.getClass()&&echo.direction.f_82479_>0&&echo.m_19749_()==s.p,"echo follows original target");
        approx(echo.getDamage(),8*.45f);
        listener.impact(new LivingDamageEvent(s.far,IronTest.from(echo),echo.getDamage()));
        for(int i=13;i<=60;i++)s.tick(i);
        approx(s.close.damage,8*.60f);approx(s.far.damage,0);approx(s.wrong.damage,0);
        check(shots.size()==3,"no recursion from echo or chain");
        s.idle();
        shots.clear();s.world.reject=true;s.tick(80);s.world.reject=false;
        for(int i=81;i<=95;i++)s.tick(i);
        check(shots.isEmpty(),"vetoed lance cannot generate split or echo");
        approx(s.close.damage,8*.60f);approx(s.far.damage,0);s.idle();
    }

    static void tempest(){
        var s=new Scene(2,6,STAR,RAIN,LANCE);
        s.kit.runes=FusionTest.runes();
        for(int t=0;t<=31;t++)s.tick(t);
        var shots=s.world.shots;
        check(shots.size()==18,"six roots with one split and one echo each");
        // Tempest fires two comets and a chain. Each family must preserve ownership and power.
        var comets=shots.stream().filter(q->q.getClass().getSimpleName().equals("Comet")).toList();
        var arcs=shots.stream().filter(q->q instanceof ChainLightning).toList();
        check(comets.size()==6&&arcs.size()==3&&shots.stream().allMatch(q->q.m_19749_()==s.p),"fusion entity families");
        for(int i=0;i<3;i++){
            float scale=new float[]{1,.55f,.45f}[i];
            approx(arcs.get(i).getDamage(),4*scale);
            approx(comets.get(new int[]{0,1,4}[i]).getDamage(),6*scale);
        }
        listener.impact(new LivingDamageEvent(s.close,IronTest.from(comets.get(0)),6));
        listener.impact(new LivingDamageEvent(s.close,IronTest.from(comets.get(1)),3.3f));
        s.tick(34);approx(s.far.damage,3.6f);
        s.idle();
        s.p.place=RuntimeTest.over;s.world.expire();
    }

    static Scene cast(Discipline path,Skill skill,int runes,int sigils){
        return cast(path,skill,null,runes,sigils);
    }
    static Scene cast(Discipline path,Skill skill,Skill reserve,int runes,int sigils){
        var s=new Scene(4,6);
        s.kit.path=path;s.kit.skill=skill;s.kit.learned=Skill.ALL;
        s.kit.talent=0;s.kit.reserve=reserve;s.kit.runes=runes;s.kit.sigils=sigils;
        check(s.fx.stars.cast(s.p,s.run,s.kit,skill,s.far),"accepted equipped cast "+skill);
        s.tick(1);
        return s;
    }
    static <T extends AbstractMagicProjectile> T single(Set<String> families,Scene s,Class<T> type){
        var shots=s.world.shots;
        check(shots.size()==1&&type.isInstance(shots.get(0)),"one native "+type.getSimpleName());
        var q=type.cast(shots.get(0));
        families.add(q.getClass().getSimpleName());
        check(q.m_19749_()==s.p&&q.getDamage()>0&&!q.removed,"active owner and damage "+s.kit.skill);
        approx(s.close.damage,0);approx(s.far.damage,0);
        return q;
    }
    static void skills(Set<String> families){
        var nature=cast(Discipline.NATURE,Skill.POISON,0,0);
        var arrow=single(families,nature,PoisonArrow.class);
        check(arrow.noGravity&&arrow.direction.f_82479_>0,"moving poison arrow");
        arrow.createPoisonCloud(new Vec3(arrow.x,arrow.y,arrow.z));
        check(arrow.clouds==0,"room-bound arrow cannot emit an independent poison cloud");
        nature.finish();
        var poison=SpellRegistry.POISON_ARROW_SPELL.get();
        poison.enabled=false;
        try{
            var fallback=cast(Discipline.NATURE,Skill.POISON,0,0);
            check(fallback.world.shots.isEmpty()&&fallback.far.damage==arrow.getDamage()
                &&fallback.bridge.formations().contains("14/15"),"disabled poison uses dungeon damage once");
            fallback.finish();
        }finally{poison.enabled=true;}

        var fire=cast(Discipline.FIRE,Skill.FIRE,0,0);
        var spark=single(families,fire,FireboltProjectile.class);
        check(spark.noGravity&&spark.direction.f_82479_>0,"direct firebolt");
        fire.kit.relics=Relics.THUNDER.bit();
        listener.impact(new LivingDamageEvent(fire.far,IronTest.from(spark),spark.getDamage()));
        listener.impact(new LivingDamageEvent(fire.close,IronTest.from(spark),spark.getDamage()));
        check(fire.fx.pending()==1,"one storm pulse from a tracked Iron projectile");
        fire.tick(2);
        approx(fire.far.damage,4);approx(fire.close.damage,4);
        fire.finish();

        var ice=cast(Discipline.ICE,Skill.GLACIER,0,0);
        var block=single(families,ice,IceBlockProjectile.class);
        var v=block.direction;
        check(block.target==ice.far&&block.airTime==6&&v.f_82479_==0&&v.f_82480_==0&&v.f_82481_==0,
            "ice block waits six ticks before its own fall");
        check(block.x==ice.far.m_20185_()&&block.z==ice.far.m_20189_()
            &&abs(block.y-ice.far.m_20186_()-3.5)<.001,"hover above target");
        ice.finish();

        var flare=cast(Discipline.FIRE,Skill.FLARE,Skill.ARCANE,Rune.SIPHON.raise(Rune.CHAIN.raise(0)),0);
        var flame=single(families,flare,FireArrowProjectile.class);
        check(flame.noGravity&&flame.direction.f_82479_>0&&flame.radius==3&&flame.tracking==null,"fire arrow splash");
        // Direct and splash damage can each reach the listener. Only one may trigger the runes.
        flare.p.hp=9;
        var src=IronTest.from(flame);
        listener.impact(new LivingDamageEvent(flare.far,src,0));
        listener.impact(new LivingDamageEvent(flare.wrong,src,4));
        check(flare.fx.pending()==0&&flare.p.hp==9,"invalid hits leave first impact available");
        listener.impact(new LivingDamageEvent(flare.far,src,flame.getDamage()));
        listener.impact(new LivingDamageEvent(flare.close,src,flame.getDamage()*.5f));
        check(flare.fx.pending()==1&&flare.p.hp==10,"one arc and one siphon per explosive arrow");
        flare.tick(2);
        check(flare.world.shots.size()==2&&flare.world.shots.get(1) instanceof FireArrowProjectile nova
            &&nova.tracking==flare.far&&nova.radius==2.75f,"single homing fire arrow from Nova");
        flare.tick(4);
        approx(flare.close.damage,flame.getDamage()*.6f);approx(flare.far.damage,0);
        flare.finish();

        var fast=new Scene(4,6);
        fast.kit.path=Discipline.FIRE;fast.kit.skill=Skill.FLARE;fast.kit.learned=Skill.ALL;fast.kit.magic=2;
        check(fast.fx.stars.cast(fast.p,fast.run,fast.kit,Skill.FLARE,fast.far),"upgraded active");
        fast.tick(1);
        var upgraded=single(families,fast,FireArrowProjectile.class);
        var vector=upgraded.direction;
        approx(upgraded.radius,3.3f);approx(upgraded.getDamage(),11.6f);
        approx((float)Math.hypot(vector.f_82479_,Math.hypot(vector.f_82480_,vector.f_82481_)),2.16f);
        fast.finish();

        var ender=cast(Discipline.ENDER,Skill.ARCANE,Skill.COMET,0,0);
        var seeker=single(families,ender,MagicArrowProjectile.class);
        check(seeker.tracking==ender.far,"homing arcane starter");
        listener.impact(new LivingDamageEvent(ender.far,IronTest.from(seeker),seeker.getDamage()));
        ender.tick(2);
        check(ender.world.shots.size()==2&&ender.world.shots.get(1) instanceof Comet comet
            &&comet.radius==3.5f&&comet.direction.f_82480_<0,"enlarged comet from Void");
        ender.finish();

        int chain=Rune.CHAIN.raise(Rune.CHAIN.raise(0));
        var lightning=cast(Discipline.ENDER,Skill.CHAIN,chain,0);
        var bolt=single(families,lightning,ChainLightning.class);
        check(bolt.maxConnections==5&&bolt.range==7&&bolt.maxConnectionsPerWave==1,"two chain ranks");
        listener.impact(new LivingDamageEvent(lightning.far,IronTest.from(bolt),bolt.getDamage()));
        check(lightning.fx.pending()==0,"native jumps already include chain ranks");
        lightning.finish();
        var storm=cast(Discipline.ENDER,Skill.CHAIN,chain,1<<Sigil.ARC.ordinal());
        var arc=single(families,storm,ChainLightning.class);
        check(arc.maxConnections==6&&arc.range==8&&arc.maxConnectionsPerWave==1,"extra connection and reach from sigil");
        storm.finish();
    }
    static void limits(){
        var scene=new Scene(3,11,LANCE);
        var world=scene.world;var p=scene.p;var run=scene.run;
        var close=scene.close;var far=scene.far;var bridge=scene.bridge;
        var entry=SpellRegistry.test.get("irons_spellbooks:lightning_lance");
        entry.enabled=false;scene.tick(80);
        check(world.shots.isEmpty()&&far.damage==8&&bridge.formations().contains("14/15"),"disabled family uses dungeon element");
        entry.enabled=true;world.reject=true;scene.tick(160);
        check(world.shots.isEmpty()&&far.damage==8,"spawn veto is final");
        world.reject=false;scene.tick(240);
        check(world.shots.size()==1&&far.damage==8,"recovery");
        var shot=new FormationEffects.Shot(FormationEffects.Missile.ICE,new FormationEffects.Point(.5,98,.5),1,0,0,4);
        for(int n=0;n<30;n++)bridge.conjure(p,run,close,shot);
        check(world.shots.size()==24,"active entity budget");
        p.place=RuntimeTest.over;world.expire();
        check(world.shots.stream().allMatch(q->q.removed),"owner left");
    }
    static void modernBook(){
        var shots=new ArrayList<AbstractMagicProjectile>();
        var field=new BlessingCritTest.Water(){
            @Override public boolean m_7967_(Entity entity){
                if(reject)return false;
                var q=(AbstractMagicProjectile)entity;
                var event=new EntityJoinLevelEvent(q);listener.reload(event);
                check(!event.isCanceled(),"book shot tracked before insertion");
                listener.spawned(event);shots.add(q);return true;
            }
        };
        field.id=RuntimeTest.vault.id;
        var p=new User(){public double m_20188_(){return 98.62;}public int m_19879_(){return 1001;}};
        p.place=field;p.x=p.z=.5;p.y=97;
        var raid=Raid.of(p);var run=EmberCrypt.session(field);
        var style=raid.dive.style;var b=raid.kit.blessings;
        b.equip(Weapon.SPELL,8);b.focus(1.3f,Skill.ICE);
        class Target extends Marked{
            Target(int id,double x){super(id,x,run.id(),true);world=field;field.guards.add(this);}
            public Set<String> m_19880_(){return Set.of(tag,"ec_run_"+run.origin,"ec_node_"+run.node());}
            public double m_20188_(){return 98.6;}
        }
        var target=new Target(1,5);
        var other=new Target(2,7);
        check(style.launch(p,run,target),"book launch");
        var missile=shots.get(0);
        check(missile instanceof io.redspace.ironsspellbooks.entity.spells.magic_missile.MagicMissileProjectile
            &&missile.m_19749_()==p&&missile.tracking==target,"real missile owner and lock");
        approx(missile.getDamage(),b.arcane());
        for(int i=0;i<12;i++)style.tick(p,run);
        approx(target.damage,0);
        b.add(Blessings.Card.STAR);b.add(Blessings.Card.ORBIT);
        check(style.launch(p,run,target)&&shots.get(1) instanceof MagicArrowProjectile,"native piercing arrow");
        var arrow=shots.get(1);
        approx(arrow.getDamage(),b.arcane()*1.15f);
        check(arrow.direction.f_82479_>missile.direction.f_82479_,"increased velocity");
        b.add(Blessings.Card.RIME);b.add(Blessings.Card.RIME);b.add(Blessings.Card.EMBER);
        check(style.launch(p,run,target),"book starfall");
        for(int t=1;t<=5;t++){
            style.tick(p,run);
            check(shots.size()==3+t/2,"staggered descent");
        }
        for(int i=2;i<5;i++){
            var comet=shots.get(i);
            check(comet instanceof Comet&&comet.y>104&&comet.direction.f_82480_<0&&comet.radius==3.25f
                &&comet.tracking==target&&comet.m_19749_()==p,"falling comet");
            approx(comet.getDamage(),b.arcane()*(i==2?1.15f:.20f));
        }
        for(var q:shots){
            var source=IronTest.from(q);
            for(var m:List.of(target,other)){
                var hit=RapidTest.attack(m,source,q.getDamage());listener.protect(hit);
                check(!hit.isCanceled()&&RapidTest.rapid(source),"book shot allowed against guard");
                listener.impact(new LivingDamageEvent(m,source,q.getDamage()));
            }
            var repeat=RapidTest.attack(target,source,q.getDamage());listener.protect(repeat);
            check(repeat.isCanceled(),"cannot hit the same mob on block and entity contact");
        }
        style.tick(p,run);
        // Three leaders and two secondary comets, each with two contacts. Only one resonance.
        approx(target.damage,0);approx(other.damage,0);
        check(shots.size()==8&&shots.get(5).getClass()==missile.getClass(),"exactly one orbit from three primaries");
        approx(shots.get(6).getDamage(),2);approx(shots.get(7).getDamage(),9);
        check(style.spellReport().contains("魔法箭 1")&&style.spellReport().contains("彗星 3"),"book diagnostics");
        style.reset();field.reject=true;target.damage=0;
        check(!style.launch(p,run,target),"vetoed starfall");
        field.reject=false;
        for(int t=0;t<15;t++)style.tick(p,run);
        check(target.damage==0&&shots.size()==8,"no copies or fallback on entity veto");
        var star=SpellRegistry.test.get("irons_spellbooks:starfall");
        star.enabled=false;
        check(style.launch(p,run,target),"disabled native family falls back");
        for(int t=0;t<13;t++)style.tick(p,run);
        star.enabled=true;
        approx(target.damage,b.arcane()*1.55f);
        check(shots.size()==8,"no disabled family emitted");
        field.time=20;
        var end=new TickEvent.LevelTickEvent();end.phase=TickEvent.Phase.END;end.level=field;
        listener.expire(end);
        check(shots.stream().allMatch(q->q.removed),"expire old book projectiles");
    }
    public static void main(String[] args)throws Exception{
        MinecraftForge.EVENT_BUS=l->listener=(IronSchoolHooks)l;
        RuntimeTest.main(args);new EmberCrypt();
        var magic=MagicData.test;magic.busy=true;magic.mana=0;
        check(SkillBook.provider().formations().contains("15/15"),"registered families");
        var families=new HashSet<String>();
        pair(families,STAR,RAIN,5);
        pair(families,LANCE,SLASH,3);
        pair(families,NEEDLE,HUNT,4);
        pair(families,WINGS,DAWN,4);
        check(families.size()==11,"legacy formation entities "+families);
        skills(families);
        check(families.size()==15,"all native entities "+families);
        runes();tempest();limits();modernBook();
        System.out.println("Pass (Iron API doubles): three book forms, native resonance, splash deduplication, 15 entities, cloudless poison, timed ice block, fire arrow splash, firebolt, adjustable lightning, first-impact rune, four passive pairs, Tempest with all modifiers, automatic blade, velocity, ownership, targeting, cooldown bypass, split, echo, caps, veto, expiry, reloaded and disabled entities.");
    }
}
