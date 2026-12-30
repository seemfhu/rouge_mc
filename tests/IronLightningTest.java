package io.embercrypt;

import java.util.*;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.entity.spells.ChainLightning;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import static io.embercrypt.CombatTest.*;
import static io.embercrypt.Blessings.Card.*;

/** Exercise our constraints and damage budgets on the Iron chain API. The actual
 * wave selection, damage type, particles and sound are owned by the installed mod. */
public class IronLightningTest {
    private static IronSchoolHooks listener;
    static class Court extends BlessingCritTest.Water {
        final List<ChainLightning> arcs=new ArrayList<>();
        public boolean m_7967_(Entity e){
            if(reject)return false;
            var q=(ChainLightning)e;
            var join=new EntityJoinLevelEvent(q);
            listener.reload(join);
            check(!join.isCanceled(),"chain tracked before spawn");
            listener.spawned(join);arcs.add(q);
            return true;
        }
        void expire(long tick){
            time=tick;
            var end=new TickEvent.LevelTickEvent();
            end.phase=TickEvent.Phase.END;end.level=this;listener.expire(end);
        }
    }
    static void strike(ChainLightning q,Marked m,float power){
        q.doHurt(m);
        approx(q.shocks.get(m),power);
        var source=IronTest.from(q);
        var attack=RapidTest.attack(m,source,power);
        listener.protect(attack);
        check(!attack.isCanceled()&&RapidTest.rapid(source),"native strike owns one rapid hit");
        listener.impact(new LivingDamageEvent(m,source,power));
        var dupe=RapidTest.attack(m,source,power);
        listener.protect(dupe);
        check(dupe.isCanceled(),"no duplicate strike");
    }
    public static void main(String[] args)throws Exception{
        MinecraftForge.EVENT_BUS=l->listener=(IronSchoolHooks)l;
        RuntimeTest.main(args);new EmberCrypt();
        var field=new Court();field.id=RuntimeTest.vault.id;
        var p=new User(){public double m_20188_(){return 98.62;}public int m_19879_(){return 1001;}};
        p.place=field;p.x=p.z=.5;p.y=97;
        var raid=Raid.of(p);var run=EmberCrypt.session(field);
        var style=raid.dive.style;var b=raid.kit.blessings;
        class Target extends Marked {
            int node=run.node();boolean alive=true;
            Target(int id,double x){super(id,x,run.id(),true);world=field;field.guards.add(this);}
            public Set<String> m_19880_(){return Set.of(tag,"ec_run_"+run.origin,"ec_node_"+node);}
            public double m_20188_(){return 98.6;}
            public boolean m_6084_(){return alive;}
            void proc(int n){for(int i=0;i<n;i++){style.echo(this,b.weapon());style.tick(p,run);}}
        }
        check(SkillBook.provider().lightningReady(),"native chain enabled");
        b.equip(Weapon.SPELL,8);b.focus(1,Skill.LIGHTNING);
        var first=new Target(1,5);
        first.proc(3);
        var solo=field.arcs.get(0);
        check(solo.initial==first&&solo.m_19749_()==p&&solo.maxConnections==1,"solo chain owner");
        strike(solo,first,6);
        check(style.spellReport().contains("连锁闪电 1"),"one native entity in status");
        approx(first.damage,0);
        b.add(CHAIN);b.add(CHAIN);b.add(CHAIN);b.add(ARC);
        var near=new Target(2,9);
        var far=new Target(3,15);
        var foreign=new Target(4,6);foreign.node++;
        first.proc(3);
        var chain=field.arcs.get(1);
        check(chain.maxConnections==3&&chain.maxConnectionsPerWave==1,"two reachable jumps");
        check(chain.hasAlreadyZapped(p)&&chain.hasAlreadyZapped(foreign),"exclude teammates and other rooms before selection");
        chain.doHurt(foreign);chain.doHurt(near);
        check(chain.shocks.isEmpty(),"first victim is locked");
        approx(style.scale(p,first,false,false),1);
        strike(chain,first,8); // Two spare links return 2 points each.
        strike(chain,near,5);
        strike(chain,far,5);
        approx(style.scale(p,near,false,false),1.18f);
        approx(style.scale(p,foreign,false,false),1);
        first.proc(2);
        check(field.arcs.size()==2,"chain impacts cannot recursively advance attacks");
        field.expire(25);check(!chain.removed,"last wave has time to land");
        field.expire(40);check(chain.removed,"cleanup");
        style.reset();b.equip(Weapon.BOW,0);b.add(SPARK);
        first.proc(3);
        var spark=field.arcs.get(2);
        check(spark.maxConnections==1,"single-target spark");
        strike(spark,first,3);spark.doHurt(near);
        check(spark.shocks.size()==1,"spark does not spread");
        style.reset();b.add(SPARK);b.add(STORM);
        first.proc(2);
        var storm=field.arcs.get(3);
        check(storm.maxConnections==2&&storm.maxConnectionsPerWave==2,"one fan within four blocks");
        strike(storm,first,6);
        storm.doHurt(far);
        strike(storm,near,6);
        check(!storm.shocks.containsKey(far),"storm cannot propagate beyond the center");
        approx(first.damage,0);approx(near.damage,0);approx(far.damage,0);
        field.reject=true;first.proc(2);field.reject=false;
        approx(first.damage,0);approx(near.damage,0);
        var spell=SpellRegistry.CHAIN_LIGHTNING_SPELL.get();
        spell.enabled=false;
        check(!SkillBook.provider().lightningReady(),"honor disabled spell");
        first.proc(2);
        approx(first.damage,6);approx(near.damage,6);approx(far.damage,0);
        spell.enabled=true;
        first.alive=false;first.proc(2);
        check(field.arcs.size()==5&&field.arcs.get(4).initial==near,"killing blow fans only to surviving neighbors");
        var stale=field.arcs.get(4);
        b.equip(Weapon.SWORD,0);
        stale.doHurt(near);
        check(stale.shocks.isEmpty(),"weapon changed");
        System.out.println("Pass (Iron API doubles): single spark, storm, resonance, refund, shock, exclusions, expiry, veto and fallback.");
    }
}
