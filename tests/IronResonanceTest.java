package io.embercrypt;

import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import io.redspace.ironsspellbooks.entity.spells.ChainLightning;
import io.redspace.ironsspellbooks.entity.spells.blood_slash.BloodSlashProjectile;
import io.redspace.ironsspellbooks.entity.spells.comet.Comet;
import io.redspace.ironsspellbooks.entity.spells.fire_arrow.FireArrowProjectile;
import io.redspace.ironsspellbooks.entity.spells.firebolt.FireboltProjectile;
import io.redspace.ironsspellbooks.entity.spells.icicle.IcicleProjectile;
import io.redspace.ironsspellbooks.entity.spells.lightning_lance.LightningLanceProjectile;
import io.redspace.ironsspellbooks.entity.spells.magic_arrow.MagicArrowProjectile;
import java.util.*;
import io.redspace.ironsspellbooks.entity.spells.blood_needle.BloodNeedle;
import io.redspace.ironsspellbooks.entity.spells.guiding_bolt.GuidingBoltProjectile;
import io.redspace.ironsspellbooks.entity.spells.small_magic_arrow.SmallMagicArrow;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BowItem;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import static io.embercrypt.Blessings.Card.*;
import static io.embercrypt.CombatTest.*;

/** Exercise the actual blessing path with the optional spell test doubles. */
public class IronResonanceTest {
    static IronSchoolHooks hooks;
    static class Court extends BlessingCritTest.Water {
        final List<AbstractMagicProjectile> shots=new ArrayList<>();
        @Override public boolean m_7967_(Entity e){
            if(!(e instanceof AbstractMagicProjectile q))return super.m_7967_(e);
            if(reject)return false;
            var join=new EntityJoinLevelEvent(q);hooks.reload(join);
            check(!join.isCanceled(),"untracked support");
            hooks.spawned(join);
            shots.add(q);return true;
        }
        AbstractMagicProjectile last(Class<?> type){
            for(int i=shots.size()-1;i>=0;i--)if(type.isInstance(shots.get(i)))return shots.get(i);
            throw new AssertionError("missing "+type);
        }
    }
    static void contact(AbstractMagicProjectile q,Marked target,boolean valid){
        var source=IronTest.from(q);
        var event=RapidTest.attack(target,source,q.getDamage());hooks.protect(event);
        check(event.isCanceled()!=valid,"contact filter "+q.getClass());
        if(valid){
            check(RapidTest.rapid(source),"support ignored rapid damage marker");
            var hit=new LivingDamageEvent(target,source,q.getDamage());
            hooks.impact(hit);hooks.impact(hit);
            var repeat=RapidTest.attack(target,source,q.getDamage());hooks.protect(repeat);
            check(repeat.isCanceled(),"replayed projectile contact");
        }
    }
    public static void main(String[] args)throws Exception{
        MinecraftForge.EVENT_BUS=l->hooks=(IronSchoolHooks)l;
        RuntimeTest.main(args);new EmberCrypt();
        var field=new Court();field.id=RuntimeTest.vault.id;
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
        var other=new Target(5,9);
        var foreign=new Target(6,4.5);foreign.node++;
        b.equip(Weapon.SWORD,0);b.add(HEAVY);b.add(LEECH);
        first.proc(3);
        var blade=field.last(BloodSlashProjectile.class);
        approx(blade.getDamage(),4);contact(blade,first,true);
        first.proc(2);check(field.shots.size()==1,"blade cannot feed next heavy strike");

        style.reset();b.equip(Weapon.BOW,0);
        contact(blade,other,false); // Weapon changed mid-flight.
        for(var c:List.of(DRAW,CHARGE,MARK,SPLIT,BLAST,SPARK))b.add(c);
        var arrow=DamageRules.Hit.roll(CombatStats.water(raid.kit,Weapon.BOW,0,0,0,false),raid.kit,run,0);
        p.held=BlessingCritTest.gear(new BowItem());
        for(int i=0;i<3;i++)check(style.volley(p,List.of(first,other),first,p.held,arrow,0,0,false),"release");
        var lance=field.last(LightningLanceProjectile.class);
        approx(lance.getDamage(),6);
        first.proc(3);
        var seeker=field.last(MagicArrowProjectile.class);
        var flame=field.last(FireArrowProjectile.class);
        check(seeker.tracking==first&&flame.tracking==first&&flame.direction.f_82480_<0,"bow tracking");
        approx(flame.radius,2.75f);
        for(var q:List.of(lance,seeker,flame)){
            contact(q,foreign,false);contact(q,first,true);
        }
        int before=field.shots.size();
        float initial=first.damage;style.tick(p,run);
        check(field.shots.size()==before&&first.damage==initial,"support cannot feed the bow proc");

        style.reset();b.equip(Weapon.SPELL,8);b.focus(1,Skill.FIRE);b.add(ORBIT);b.add(BOUNCE);
        first.proc(3);
        var star=field.last(Comet.class);
        check(star.tracking==other&&star.y>100&&star.direction.f_82480_<0,"meteor selects a second guard");
        approx(star.radius,2.75f);approx(star.getDamage(),b.arcane()*.6f);
        contact(star,foreign,false);contact(star,other,true);
        before=field.shots.size();style.tick(p,run);
        check(field.shots.size()==before,"meteor must not trigger another bounce");
        for(var q:List.of(blade,lance,seeker,flame,star)){
            check(q.m_19749_()==p&&q.noGravity&&q.direction!=null,"owner and velocity");
            contact(q,foreign,false);
        }
        for(var name:List.of("血刃","闪电长矛","追星箭","爆炎矢","星坠"))
            check(style.spellReport().contains(name+" 1"),"native counter "+name);

        // Clear the previous book ranks. The weapon-neutral spark creates a
        // different chain from the elemental one, which is dispatched last.
        style.reset();b.equip(Weapon.SWORD,0);b.equip(Weapon.SPELL,8);
        b.add(EMBER);b.add(RIME);b.add(CHAIN);
        first.proc(3);first.damage=0;
        var fire=field.last(FireboltProjectile.class);
        var ice=field.last(IcicleProjectile.class);
        var thunder=field.last(ChainLightning.class);
        before=field.shots.size();
        contact(fire,first,true);
        var source=IronTest.from(ice);
        hooks.impact(new LivingDamageEvent(first,source,ice.getDamage())); // no accepted contact
        var attack=RapidTest.attack(first,source,ice.getDamage());hooks.protect(attack);
        check(!attack.isCanceled(),"ice contact");
        hooks.impact(new LivingDamageEvent(first,source,0));
        style.tick(p,run);approx(first.damage,0);
        check(field.shots.size()==before,"miss and zero damage do not arm a pair");
        var hit=new LivingDamageEvent(first,source,ice.getDamage());
        hooks.impact(hit);hooks.impact(hit);contact(thunder,first,true);
        style.tick(p,run);approx(first.damage,5);
        var overload=field.last(FireArrowProjectile.class);
        check(overload!=flame&&overload.tracking==first,"overload drops on confirmed victim");
        contact(overload,first,true);
        style.tick(p,run);approx(first.damage,9);
        check(field.shots.size()==before+1,"no duplicate elemental release");
        for(var name:List.of("超载","雾爆","霜雷"))
            check(style.combos.report().contains(name+" 1"),"reaction counter "+name);

        style.reset();first.damage=0;before=field.shots.size();
        field.reject=true;
        style.combos.shoot(p,run,first,FormationEffects.Missile.FLAME,6,2.75f);
        field.reject=false;
        for(int i=0;i<4;i++)style.tick(p,run);
        approx(first.damage,0);
        var nativeArrow=SpellRegistry.test.get("irons_spellbooks:fire_arrow");
        nativeArrow.enabled=false;
        style.combos.shoot(p,run,first,FormationEffects.Missile.FLAME,6,2.75f);
        nativeArrow.enabled=true;
        for(int i=0;i<2;i++)style.tick(p,run);
        approx(first.damage,0);
        for(int i=0;i<4;i++)style.tick(p,run);
        approx(first.damage,6);approx(foreign.damage,0);
        check(field.shots.size()==before&&style.spellReport().contains("替代 1")
                &&style.spellReport().contains("拦截 1"),"disabled spell and spawn veto are distinct");
        style.reset();
        // Retire previous simulated projectiles before the next three builds.
        field.time+=60;
        var end=new net.minecraftforge.event.TickEvent.LevelTickEvent();
        end.phase=net.minecraftforge.event.TickEvent.Phase.END;end.level=field;hooks.expire(end);
        check(field.shots.stream().allMatch(q->q.removed),"previous flights expired");
        field.shots.clear();
        b.equip(Weapon.SWORD,0);b.add(FURY);b.add(REAP);p.hp=5;
        first.proc(2);
        var needle=field.last(BloodNeedle.class);
        approx(needle.getDamage(),4);contact(needle,first,true);
        check(field.shots.size()==1,"blood hunt lockout");
        style.reset();b.equip(Weapon.BOW,0);b.add(SIGHT);b.add(VOLLEY);
        for(int i=0;i<2;i++)check(style.volley(p,List.of(other),other,p.held,arrow,0,0,false),"long bow");
        var falling=field.last(SmallMagicArrow.class);
        check(falling.direction.f_82480_<0&&falling.y>100,"falling volley");
        contact(falling,other,true);
        style.reset();b.equip(Weapon.SPELL,8);b.add(POWER);b.add(STAR);
        first.proc(4);
        var guide=field.last(GuidingBoltProjectile.class);
        approx(guide.getDamage(),4);contact(guide,first,true);
        for(var name:List.of("血针","天矢","辉星"))
            check(style.spellReport().contains(name+" 1"),"late native counter "+name);
        System.out.println("Pass (test doubles): eight native resonance projectiles, ownership, room, confirmed pairs, no recursion, veto and timed fallback.");
    }
}
