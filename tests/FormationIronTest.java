package io.embercrypt;

import java.util.*;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import io.redspace.ironsspellbooks.entity.spells.ChainLightning;
import net.minecraft.world.entity.Entity;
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
    public static void main(String[] args)throws Exception{
        MinecraftForge.EVENT_BUS=l->listener=(IronSchoolHooks)l;
        RuntimeTest.main(args);new EmberCrypt();
        var world=new ArenaField();world.id=RuntimeTest.vault.id;
        var p=new User(){public int m_19879_(){return 89;} public double m_20188_(){return 98.65;}};
        p.place=world;p.x=p.z=.5;p.y=97;
        var raid=Raid.of(p);var k=raid.kit;
        var run=EmberCrypt.session(world);run.tick(new VaultWorld(world),true,false);
        var bridge=SkillBook.provider();
        var fx=raid.skills.effects;var stars=fx.stars;
        var close=new Guard(world,1,3);var far=new Guard(world,2,11);
        var wrong=world.foe(3,2,1,true);
        var magic=MagicData.test;magic.busy=true;magic.mana=0;
        check(bridge.formations().contains("11/11"),"registered families");
        for(Formation f:values())k.formations=f.raise(k.formations);
        k.runes=0xfff;
        stars.release(p,run,k,1);stars.impact(p,run,k,close);
        stars.dash(p,run,k);stars.kill(p,run,k,close);
        for(int i=0;i<3;i++)stars.strike(p,run,k,close);
        for(int i=0;i<14;i++){
            int before=world.shots.size();
            stars.tick(p,run,k,bridge);world.expire();world.time++;
            check(world.shots.size()-before<=4,"burst budget");
        }
        check(world.shots.size()==16,"scheduled size "+world.shots.size());
        var families=new HashSet<String>();var ice=new ArrayList<Double>();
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
        check(families.size()==11&&ice.size()==2&&(ice.get(0)-p.z)*(ice.get(1)-p.z)<0,"families and wings "+families);
        check(stars.pending()==0&&fx.pending()==0&&p.hp==10&&magic.starts==0&&magic.attempts==0&&magic.busy&&magic.mana==0,
            "no primary effects, cast or extra charge");
        world.time=60;world.expire();
        for(var q:world.shots){
            check(q.removed,"timed cleanup");
            var reload=new EntityJoinLevelEvent(q);listener.reload(reload);
            check(reload.isCanceled(),"orphan removed before first tick");
        }
        world.shots.clear();
        var entry=SpellRegistry.test.get("irons_spellbooks:lightning_lance");
        entry.enabled=false;k.runes=0;k.formations=LANCE.raise(0);world.time=80;stars.tick(p,run,k,bridge);
        check(world.shots.isEmpty()&&far.damage==8&&bridge.formations().contains("10/11"),"disabled family uses dungeon element");
        entry.enabled=true;world.reject=true;world.time=160;stars.tick(p,run,k,bridge);
        check(world.shots.isEmpty()&&far.damage==8,"spawn veto is final");
        world.reject=false;world.time=240;stars.tick(p,run,k,bridge);
        check(world.shots.size()==1&&far.damage==8,"recovery");
        var shot=new FormationEffects.Shot(FormationEffects.Missile.ICE,new FormationEffects.Point(.5,98,.5),1,0,0,4);
        for(int n=0;n<30;n++)bridge.conjure(p,run,close,shot);
        check(world.shots.size()==24,"active entity budget");
        p.place=RuntimeTest.over;world.expire();
        check(world.shots.stream().allMatch(q->q.removed),"owner left");
        System.out.println("Pass (Iron API doubles): 11 formation entities, 16 shots, altitude, crossfire, velocity, ownership, targeting, no casting, cooldown bypass, no recursion, per-tick and live caps, veto, expiry, reloaded and disabled entities.");
    }
}
