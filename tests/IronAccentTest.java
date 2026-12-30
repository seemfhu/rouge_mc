package io.embercrypt;

import java.util.*;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import io.redspace.ironsspellbooks.entity.spells.firebolt.FireboltProjectile;
import io.redspace.ironsspellbooks.entity.spells.icicle.IcicleProjectile;
import io.redspace.ironsspellbooks.entity.spells.guiding_bolt.GuidingBoltProjectile;
import io.redspace.ironsspellbooks.entity.spells.magic_missile.MagicMissileProjectile;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import static io.embercrypt.CombatTest.*;
import static io.embercrypt.Blessings.Card.*;

public class IronAccentTest {
    static IronSchoolHooks listener;
    static void contact(AbstractMagicProjectile q,Marked victim,boolean valid){
        var source=IronTest.from(q);
        var attack=RapidTest.attack(victim,source,q.getDamage());listener.protect(attack);
        check(attack.isCanceled()!=valid,"one contact per locked target");
        if(valid){
            check(RapidTest.rapid(source),"supplement ignores i-frames");
            var e=new LivingDamageEvent(victim,source,q.getDamage());
            listener.impact(e);listener.impact(e);
        }
    }
    public static void main(String[] args)throws Exception{
        MinecraftForge.EVENT_BUS=l->listener=(IronSchoolHooks)l;
        RuntimeTest.main(args);new EmberCrypt();
        var shots=new ArrayList<AbstractMagicProjectile>();
        var field=new BlessingCritTest.Water(){
            @Override public boolean m_7967_(Entity e){
                if(reject)return false;
                shots.add((AbstractMagicProjectile)e);return true;
            }
        };
        field.id=RuntimeTest.vault.id;
        var p=new User(){public double m_20188_(){return 98.62;}public int m_19879_(){return 1001;}};
        p.place=field;p.x=p.z=.5;p.y=97;
        var raid=Raid.of(p);var run=EmberCrypt.session(field);
        var style=raid.dive.style;var b=raid.kit.blessings;
        class Target extends Marked {
            int node=run.node();
            Target(int id,double x){super(id,x,run.id(),true);world=field;field.guards.add(this);}
            public Set<String> m_19880_(){return Set.of(tag,"ec_run_"+run.origin,"ec_node_"+node);}
            public double m_20188_(){return 98.6;}
            void proc(int n){for(int i=0;i<n;i++){style.echo(this,b.weapon());style.tick(p,run);}}
        }
        var first=new Target(4,4);
        b.equip(Weapon.SPELL,8);b.focus(1,Skill.FIRE);b.add(RIME);
        first.proc(3);
        check(shots.size()==2&&shots.get(0) instanceof FireboltProjectile&&shots.get(1) instanceof IcicleProjectile,"element pair");
        for(var q:shots)check(q.m_19749_()==p&&q.tracking==first&&q.noGravity&&q.direction.f_82479_>0,"native owner, lock, velocity");
        check(shots.get(0).z!=shots.get(1).z,"split origin");
        for(int i=0;i<7;i++)style.tick(p,run);
        approx(first.damage,0);
        var other=new Target(5,8);
        contact(shots.get(0),other,false);
        contact(shots.get(0),first,true);contact(shots.get(0),first,false);
        contact(shots.get(1),first,true);
        for(int i=0;i<12;i++)style.tick(p,run);
        approx(first.damage,4);approx(other.damage,0);
        check(shots.size()==2,"no proc recursion");
        b.add(BOUNCE);first.proc(1);
        var bounce=shots.get(2);
        check(bounce instanceof MagicMissileProjectile&&bounce.m_19749_()==p&&bounce.tracking==other
                &&bounce.x==first.m_20185_(),"refraction origin, target and real owner");
        approx(bounce.getDamage(),b.arcane()*.42f);
        other.node++;contact(bounce,other,false);other.node--;
        style.reset();b.equip(Weapon.SWORD,0);b.add(RIPOSTE);
        contact(bounce,other,false);
        style.retaliate(p,run,first);
        check(shots.size()==4&&shots.get(3) instanceof GuidingBoltProjectile,"holy retaliation");
        approx(shots.get(3).getDamage(),4);
        field.reject=true;
        style.retaliate(p,run,first);
        approx(first.damage,4);
        field.reject=false;
        var spell=SpellRegistry.test.get("irons_spellbooks:guiding_bolt");
        spell.enabled=false;style.retaliate(p,run,first);spell.enabled=true;
        approx(first.damage,8);
        check(style.spellReport().contains("发射 4")&&style.spellReport().contains("替代 1")
                &&style.spellReport().contains("拦截 1"),"diagnostics distinguish spawn, fallback, veto");
        for(var name:List.of("火焰箭","冰锥","魔法飞弹","曳光弹"))
            check(style.spellReport().contains(name+" 1"),"missing native count for "+name);
        check(shots.size()==4,"veto and fallback cannot launch");
        System.out.println("Pass (test doubles): fire, ice, holy and refraction entities, owner, timing, target, proc, room, veto and fallback.");
    }
}
