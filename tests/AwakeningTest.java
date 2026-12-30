package io.embercrypt;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraftforge.event.entity.living.*;
import static io.embercrypt.Blessings.Card.*;
import static io.embercrypt.CombatTest.*;

public class AwakeningTest {
    static class City extends BlessingCritTest.Water {
        final List<Arrow> shots=new ArrayList<>();
        @Override public boolean m_7967_(Entity e){
            boolean ok=super.m_7967_(e);
            if(ok)shots.add((Arrow)e);
            return ok;
        }
    }
    static class Guard extends Marked {
        float hp=20;
        Guard(int id,double x){super(id,x,run.id(),true);world=city;city.guards.add(this);}
        public Set<String> m_19880_(){return Set.of(tag,"ec_run_"+run.origin,"ec_node_"+run.node());}
        public float m_21223_(){return hp;}
        public double m_20188_(){return 98.5;}
    }
    static class Duelist extends User {
        boolean protectedHand,failSwing;
        public double m_20188_(){return 98.6;}
        @Override public void m_5706_(Entity e){
            protectedHand=DamageRules.keepsEdge(this,held);
            check(!DamageRules.keepsEdge(this,new ItemStack()),"never cover other stacks");
            if(failSwing)throw new IllegalStateException("simulated item veto");
        }
    }
    static City city;
    static Duelist p;
    static Raid raid;
    static Journey run;
    static Awakening unit(Weapon weapon,Blessings.Card... cards){
        var b=new Blessings();b.equip(weapon,6);
        for(var c:cards)b.add(c);
        return new Awakening(b);
    }
    static void proc(Awakening a,Guard foe,Weapon weapon){
        a.echo(foe,weapon);a.tick(p,run);
    }
    static void blades(){
        city.guards.clear();
        var a=new Guard(1,2);var other=new Guard(2,4);
        var sword=unit(Weapon.SWORD);
        approx(sword.defend(10),8.8f);
        proc(sword,a,Weapon.SWORD);proc(sword,a,Weapon.SWORD);approx(a.damage,0);
        proc(sword,a,Weapon.SWORD);approx(a.damage,5);approx(other.damage,6);
        var axe=unit(Weapon.AXE,SWEEP,HEAVY,BLADESTORM,EDGE,SUNDER);
        approx(axe.scale(p,a,true,false),1.35f);
        proc(axe,a,Weapon.AXE);approx(other.damage,9);
        proc(axe,a,Weapon.AXE);approx(a.damage,17);approx(other.damage,20);
        for(int i=0;i<2;i++)axe.tick(p,run);
        approx(a.damage,17);approx(other.damage,20);
        axe.tick(p,run);approx(a.damage,23);approx(other.damage,26);
        approx(axe.scale(p,a,false,false),1.08f);
        for(int i=0;i<60;i++)axe.tick(p,run);
        approx(axe.scale(p,a,false,false),1);
        var block=unit(Weapon.SWORD,PARRY,AEGIS,RIPOSTE,FRENZY,LEECH,FURY,REAP);
        approx(block.defend(10),8.2f);block.defend(10);approx(block.defend(10),0);
        block.retaliate(p,run,a);approx(a.damage,27);
        p.hp=6;a.hp=5;
        approx(block.scale(p,a,true,false),1.34f);
        proc(block,a,Weapon.SWORD);approx(p.hp,7);approx(a.damage,31); // low-health blood needle
        // An out-of-sight guard may not receive a deferred pulse.
        a.visible=false;block.retaliate(p,run,a);approx(a.damage,31);a.visible=true;
        var far=new Guard(3,8.5);var far2=new Guard(4,9);var far3=new Guard(5,10);
        check(Awakening.target(p,List.of(a,far,far2,far3),3,Weapon.AXE)==a,"do not miss an in-range hit");
        check(Awakening.target(p,List.of(other,far,far2,far3),3,Weapon.AXE)==far,"axe pursues packs");
        var b=raid.kit.blessings;b.activate(Weapon.SWORD);
        var u=CombatStats.water(raid.kit,Weapon.SWORD,7,2.5,0,false);
        check(u.interval()==8&&CombatStats.water(raid.kit,Weapon.SWORD,7,1.25,0,false).interval()==16,"native speed");
        p.held=BlessingCritTest.gear(new SwordItem());
        var hit=DamageRules.Hit.roll(u,raid.kit,run,0);
        check(!DamageRules.keepsEdge(p,p.held),"no global unbreakable");
        DamageRules.strike(p,a,hit);
        check(p.protectedHand&&!DamageRules.keepsEdge(p,p.held),"scope wear cancellation to automatic attack");
        p.failSwing=true;
        try{DamageRules.strike(p,a,hit);throw new AssertionError("missing failure");}
        catch(IllegalStateException expected){check(!DamageRules.keepsEdge(p,p.held),"restore after item exception");}
    }

    static void archery(){
        city.guards.clear();city.shots.clear();
        var m=new Guard(21,8.5);var back=new Guard(22,10.5);
        var b=raid.kit.blessings;b.equip(Weapon.BOW,0);
        for(var card:List.of(SPLIT,PIERCE,BLAST,FRAG,VOLLEY,MARK,CHARGE))b.add(card);
        var style=raid.dive.style;style.reset();
        var stats=CombatStats.water(raid.kit,Weapon.BOW,0,0,0,false);
        var hit=DamageRules.Hit.roll(stats,raid.kit,run,0);
        var custom=new BowItem(){
            int called;
            public AbstractArrow customArrow(AbstractArrow a){called++;return a;}
        };
        p.held=BlessingCritTest.gear(custom);
        city.reject=true;
        check(!style.volley(p,List.of(m,back),m,p.held,hit,0,1,true),"veto prevents secondary arrows");
        city.reject=false;
        check(style.volley(p,List.of(m,back),m,p.held,hit,0,1,true),"release");
        check(city.shots.size()==2&&custom.called==3&&p.held.wear==0,"real arrows / customization / no wear");
        var main=city.shots.get(0);var extra=city.shots.get(1);
        approx((float)main.damage,3*1.06f*1.2f);
        check(main.pierce==1&&main.fireSeconds==100&&main.punch==1&&extra.pierce==0,"native pierce");
        check(extra.dx==10&&extra.damage<main.damage&&extra.owner==p,"other target");
        var source=arrow(p,main);
        DamageRules.landed(new LivingDamageEvent(m,source,5));
        var pass=new LivingAttackEvent(back,source,5);DamageRules.protect(pass);
        check(!pass.isCanceled(),"penetrating flight stays authorized");
        DamageRules.landed(new LivingDamageEvent(back,source,5));
        var expired=new LivingAttackEvent(m,source,5);DamageRules.protect(expired);
        check(expired.isCanceled(),"contact limit");
        DamageRules.landed(new LivingDamageEvent(back,arrow(p,extra),2));
        style.tick(p,run);
        approx(m.damage,10);approx(back.damage,10);
        approx(style.scale(p,m,false,true),1.12f);approx(style.scale(p,back,false,true),1);
        approx(style.scale(p,m,false,false),1);
        city.guards.remove(back);city.shots.clear();
        style.volley(p,List.of(m),m,p.held,hit,0,0,false);
        check(city.shots.size()==3&&city.shots.get(2).dx==8&&city.shots.get(1).damage>0,"single target convergence");
        city.shots.clear();style.volley(p,List.of(m),m,p.held,hit,0,0,false);
        approx((float)city.shots.get(0).damage,(float)main.damage*1.4f);
        var bow=BlessingCritTest.gear(new BowItem(){
            public AbstractArrow customArrow(AbstractArrow a){
                var result=new Arrow(city,p);
                result.m_36781_(7);
                return result;
            }
        });
        city.shots.clear();style.volley(p,List.of(m),m,bow,hit,0,0,false);
        approx((float)city.shots.get(0).damage,(float)main.damage*1.6f);
        approx((float)city.shots.get(1).damage,3*.19f*1.6f);
        check(city.shots.get(0).pierce==1,"replacement arrow customization");
    }
    static void spells(){
        city.guards.clear();var m=new Guard(31,2);
        var b=new Blessings();b.equip(Weapon.SPELL,8);
        b.focus(1.3f,Skill.ICE);
        approx(b.arcane(),9.8f*1.3f);
        b.focus(Float.NaN,null);approx(b.arcane(),9.8f);
        b.add(BOUNCE);b.add(BOUNCE);b.add(BOUNCE);
        var wizard=new Awakening(b);
        proc(wizard,m,Weapon.SPELL);
        approx(m.damage,3*.4f*.42f*b.arcane());
        var other=new Guard(32,3.5);float before=m.damage;
        proc(wizard,m,Weapon.SPELL);
        approx(other.damage,.42f*b.arcane());approx(m.damage-before,2*.4f*.42f*b.arcane());
        city.guards.remove(other);
        for(var element:List.of(Skill.ARCANE,Skill.FIRE,Skill.ICE,Skill.LIGHTNING)){
            m.damage=0;b=new Blessings();b.equip(Weapon.SPELL,6);b.focus(1,element);wizard=new Awakening(b);
            for(int i=0;i<3;i++){
                check(wizard.launch(p,run,m),"missile launched");
                for(int j=0;j<15;j++)wizard.tick(p,run);
            }
            float bonus=switch(element){case FIRE->6;case ICE->3;case LIGHTNING->6;default->b.arcane()*.45f;};
            approx(m.damage,3*b.arcane()+bonus);
        }
        wizard=unit(Weapon.SPELL,RIME,RIME,DOUBLE,SHATTER,EMBER,EMBER,STAR,PYRE,CHAIN,CHAIN,BOUNCE,ARC);
        for(int i=0;i<3;i++)proc(wizard,m,Weapon.SPELL);
        approx(wizard.scale(p,m,false,false),1.18f);
        float old=m.damage;
        proc(wizard,m,Weapon.SPELL);
        check(m.damage>=old+8,"shatter with next missile");
        old=m.damage;wizard.reset();
        for(int i=0;i<30;i++)wizard.tick(p,run);
        approx(m.damage,old);approx(wizard.scale(p,m,false,false),1);
        m.visible=false;check(!wizard.launch(p,run,m),"no shot through walls");
    }
    static void bookForms(){
        city.guards.clear();
        var front=new Guard(40,5);
        var back=new Guard(41,7);
        var hidden=new Guard(42,6);hidden.visible=false;
        var b=new Blessings();
        var data=new CompoundTag();b.bind(data);b.equip(Weapon.SPELL,8);b.focus(1.3f,Skill.ICE);
        b.add(CHANCE);b.add(POWER);b.add(STAR);
        check(b.form()==Blessings.Form.MISSILE&&Blessings.arcaneRanks(b.ranks())==1,"only arcane ranks evolve a book");
        var style=new Awakening(b);
        check(style.launch(p,run,front),"base missile");
        for(int i=0;i<12;i++)style.tick(p,run);
        approx(front.damage,b.arcane());approx(back.damage,0);
        b.add(STAR);style.reset();front.damage=0;
        check(b.form()==Blessings.Form.ARROW,"two earned ranks");
        check(style.launch(p,run,front),"arrow fallback");
        for(int i=0;i<12;i++)style.tick(p,run);
        approx(front.damage,b.arcane()*1.15f);approx(back.damage,front.damage);approx(hidden.damage,0);
        b.add(ORBIT);b.add(EMBER);b.add(CHAIN);b.save();
        var restored=new Blessings();restored.bind(data);restored.equip(Weapon.SPELL,8);
        check(restored.form()==Blessings.Form.CASCADE&&Blessings.arcaneRanks(restored.ranks())==5,"persistent form");
        restored.equip(Weapon.BOW,0);
        check(restored.form()==Blessings.Form.MISSILE,"refund also removes stale form");
        style.reset();front.damage=back.damage=0;
        check(style.launch(p,run,front),"rain fallback");
        for(int i=0;i<5;i++)style.tick(p,run);
        approx(front.damage,b.mainSpell());
        for(int i=0;i<10;i++)style.tick(p,run);
        approx(front.damage,b.arcane()*1.55f);approx(back.damage,front.damage);approx(hidden.damage,0);
        style.launch(p,run,front);style.reset();front.damage=0;
        for(int i=0;i<15;i++)style.tick(p,run);
        approx(front.damage,0);
    }
    static void drafts(){
        var random=new Random(7182);
        var found=EnumSet.noneOf(Blessings.Card.class);
        for(var w:List.of(Weapon.SWORD,Weapon.AXE,Weapon.BOW,Weapon.SPELL)){
            for(int sample=0;sample<64;sample++){
                var b=new Blessings();b.equip(w,8);
                for(int i=0;i<33;i++){
                    if(i%2==1)b.clear(i/4,i%4==1?Moon.WEST:Moon.BOSS,true);
                    else for(int j=0;j<5;j++)b.kill();
                    b.draft(random);if(b.token()==0)break;
                    var cards=b.hand();
                    check(new HashSet<>(cards).size()==cards.size()&&cards.size()<=3,"draft uniqueness");
                    if(i==0)check(!cards.get(0).group().equals("通用")&&cards.get(1).group().equals("通用"),"balanced starter");
                    for(var c:cards){
                        check(b.accepts(c)&&c.rare()!=c.requires().isEmpty(),"eligible recipe");
                        found.add(c);
                    }
                    check(b.choose(b.token(),random.nextInt(cards.size())),"choose");
                }
            }
        }
        check(found.size()==Blessings.Card.values().length,"every card reachable "+found.size());
        var data=new CompoundTag();var b=new Blessings();b.bind(data);b.equip(Weapon.AXE,0);
        b.add(HEAVY);b.add(HEAVY);b.add(CHANCE);
        b.equip(Weapon.SWORD,0);check(b.rank(HEAVY)==2,"same family");
        b.equip(Weapon.BOW,0);check(b.rank(HEAVY)==0&&b.rank(CHANCE)==1,"no orphan ranks");
        var restored=new Blessings();restored.bind(data);restored.equip(Weapon.BOW,0);
        for(int i=0;i<2;i++){
            restored.draft(random);check(restored.hand().stream().allMatch(c->c.group().equals("弓术")),"school refund");
            check(restored.choose(restored.token(),0),"redeem");
        }
        restored.draft(random);
        check(restored.token()==0&&restored.xp()==0&&restored.level()==1,"no free XP, levels or repeated refunds");
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        city=new City();city.id=RuntimeTest.vault.id;
        p=new Duelist();p.place=city;p.x=.5;p.y=97;p.z=.5;
        raid=Raid.of(p);run=EmberCrypt.session(city);
        blades();archery();spells();bookForms();drafts();
        System.out.println("Pass: melee chains, parry, native speed, scoped durability, real volleys, pierce, single-target returns, four affinities, three book forms, piercing, delayed splash, refunds and 256 drafts through all "+Blessings.Card.values().length+" cards.");
    }
}
