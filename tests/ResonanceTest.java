package io.embercrypt;

import java.util.*;
import io.embercrypt.api.ActionFXBridge;
import io.embercrypt.api.ActionFXBridge.Kind;
import static io.embercrypt.AwakeningTest.*;
import static io.embercrypt.Blessings.Card.*;
import static io.embercrypt.CombatTest.*;
import static io.embercrypt.Resonance.*;

public class ResonanceTest {
    static final ArrayList<ActionFXBridge.Event> cues=new ArrayList<>();
    static void waitFor(Awakening a,int n){for(int i=0;i<n;i++)a.tick(p,run);}
    static void connect(Awakening a,Guard target,Weapon w,int n){for(int i=0;i<n;i++)proc(a,target,w);}
    static long count(Kind kind){return cues.stream().filter(e->e.kind()==kind).count();}
    static void burst(Awakening unit,Guard target,Skill... order){
        for(var type:order)if(type==Skill.LIGHTNING)unit.charged(target);
        else unit.accentLanded(p,run,target,type,2);
    }
    static void reactions(){
        for(var first:List.of(Skill.FIRE,Skill.ICE,Skill.LIGHTNING)){
            for(var last:List.of(Skill.FIRE,Skill.ICE,Skill.LIGHTNING)){
                if(first==last)continue;
                city.guards.clear();cues.clear();
                var target=new Guard(10,3);var side=new Guard(11,4);var wall=new Guard(12,3.2);
                wall.visible=false;
                var a=unit(Weapon.SPELL,EMBER,CHAIN,RIME);
                burst(a,target,first,last,first,last);
                approx(side.damage,0);waitFor(a,5);
                int expected=first!=Skill.LIGHTNING&&last!=Skill.LIGHTNING?5:
                    first!=Skill.FIRE&&last!=Skill.FIRE?4:6;
                approx(side.damage,expected);approx(wall.damage,0);
                burst(a,target,last,first);waitFor(a,6);approx(side.damage,expected);
                waitFor(a,10);burst(a,target,last,first);waitFor(a,5);approx(side.damage,expected*2);
                a.reset();side.damage=0;
                burst(a,target,last);waitFor(a,13);burst(a,target,first);waitFor(a,5);approx(side.damage,0);
                a.reset();burst(a,target,first);burst(a,side,last);waitFor(a,5);
                check(count(Kind.STEAM)+count(Kind.FROST_STORM)+count(Kind.OVERLOAD)==2,"per-victim pairing");
            }
        }
        city.guards.clear();cues.clear();
        var a=unit(Weapon.SPELL,EMBER,CHAIN,RIME);
        var target=new Guard(13,3);var other=new Guard(14,4);
        burst(a,target,Skill.ICE,Skill.LIGHTNING,Skill.FIRE);
        waitFor(a,4);approx(other.damage,15);
        waitFor(a,30);approx(other.damage,15);
        burst(a,target,Skill.ICE,Skill.FIRE);a.reset();waitFor(a,5);approx(other.damage,15);
        a=unit(Weapon.SPELL,BOUNCE,NOVA,STAR);
        burst(a,target,Skill.ARCANE,Skill.ARCANE);waitFor(a,2);
        approx(other.damage,18);check(count(Kind.NOVA)==1,"one nova per eight ticks");
    }
    static void pulse(){
        city.guards.clear();cues.clear();
        var front=new Guard(17,3);var other=new Guard(18,5);
        var a=unit(Weapon.BOW,HASTE,RING,SPARK);
        connect(a,front,Weapon.BOW,4);approx(front.damage,7);approx(other.damage,4);
        front.x=11;
        waitFor(a,3);approx(other.damage,4);
        waitFor(a,1);approx(other.damage,6);approx(front.damage,7);
        check(count(Kind.ECHO)==1&&count(Kind.OVERLOAD)==1,"echo at captured point");
        check(a.combos.report().contains("潮雷 1")&&a.combos.report().contains("回潮 1"),"universal reports");
        var solo=unit(Weapon.BOW,RING);connect(solo,front,Weapon.BOW,4);
        approx(front.damage,11);approx(other.damage,6);
        a.reset();connect(a,front,Weapon.BOW,4);
        p.x=30;waitFor(a,4);p.x=.5;
        approx(front.damage,18);
    }
    static void paths(){
        city.guards.clear();cues.clear();
        var front=new Guard(19,2);var other=new Guard(20,4);
        var blade=unit(Weapon.SWORD,HEAVY,LEECH);
        connect(blade,front,Weapon.SWORD,3);
        approx(other.damage,6);waitFor(blade,2);approx(other.damage,10);
        var retort=unit(Weapon.SWORD,SWEEP,RIPOSTE);
        retort.retaliate(p,run,front);approx(other.damage,13);
        retort.retaliate(p,run,front);approx(other.damage,13);
        var breaker=unit(Weapon.SWORD,SUNDER,SPARK);
        connect(breaker,front,Weapon.SWORD,4);
        check(breaker.combos.report().contains("裂霆 1"),"broken target discharge");
        var sword=unit(Weapon.SWORD,SWEEP,BLADESTORM,HEAVY);
        connect(sword,front,Weapon.SWORD,3);
        var late=new Guard(21,5);other.x=10;
        float previous=other.damage;
        waitFor(sword,3);approx(late.damage,6);approx(other.damage,previous);
        var book=unit(Weapon.SPELL,POWER,STAR);
        connect(book,front,Weapon.SPELL,4);
        check(book.combos.report().contains("辉星 1"),"fourth primary");
        var b=raid.kit.blessings;b.equip(Weapon.BOW,0);b.add(SIGHT);b.add(VOLLEY);
        var bow=raid.dive.style;bow.reset();
        var stats=CombatStats.water(raid.kit,Weapon.BOW,0,0,0,false);
        var hit=DamageRules.Hit.roll(stats,raid.kit,run,0);
        for(int i=0;i<2;i++)check(bow.volley(p,List.of(other),other,BlessingCritTest.gear(new net.minecraft.world.item.BowItem()),hit,0,0,false),"bow launch");
        approx(other.damage,previous+5);
        check(bow.combos.report().contains("天矢 1"),"long volley");
    }
    static void recipes(){
        var distinct=new HashSet<Set<Blessings.Card>>();
        for(var pair:Resonance.values()){
            check(distinct.add(Set.of(pair.first,pair.second)),"duplicate recipe");
            var b=new Blessings();
            check(!pair.active(b)&&!pair.unlocks(b.ranks(),pair.first),"empty pair");
            b.add(pair.second);
            check(pair.unlocks(b.ranks(),pair.first),"pick preview");
            b.add(pair.first);
            check(pair.active(b)&&pair.active(b.ranks())&&!pair.unlocks(b.ranks(),pair.second),"passive ranks");
            var tag=new net.minecraft.nbt.CompoundTag();
            b.bind(tag);b.add(pair.first);b.add(pair.second);b.save();
            var restored=new Blessings();restored.bind(tag);
            check(pair.active(restored),"restore from existing ranks");
        }
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        city=new City();city.id=RuntimeTest.vault.id;
        p=new Duelist();p.place=city;p.x=p.z=.5;p.y=97;p.hp=20;
        raid=Raid.of(p);run=EmberCrypt.session(city);
        try(var sub=ActionFXBridge.subscribe(cues::add)){
            recipes();reactions();pulse();paths();
        }
        System.out.println("Pass: "+Resonance.values().length+" saved pairs, six element orders, triple, per-target timing, lockout, reset, delayed geometry, bow, melee and spell fallback.");
    }
}
