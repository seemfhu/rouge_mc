#!/usr/bin/env bash
# Isolated encounter doubles for the production scheduler, missiles and impacts.
set -euo pipefail
dir=$(mktemp -d work/combat/test/tmp.XXXXXX)
trap 'rm -rf "$dir"' EXIT
cat >"$dir/FireFightTest.java" <<'JAVA'
package io.embercrypt;
import io.embercrypt.api.ActionFXBridge.Kind;
import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import net.minecraft.core.particles.*;

class Combat {static void face(ServerPlayer p,Mob m){}}
class FireCasting {
    static class Trace {int active,starts,cancels,releases,reports,aim;}
    static final Map<ServerPlayer,Trace> trace=new IdentityHashMap<>();
    static Trace of(ServerPlayer p){return trace.computeIfAbsent(p,key->new Trace());}
    static int cone(float yaw,int half,int range){
        return Math.floorMod(Math.round(yaw),360)|(half<<9)|(range<<16);
    }
    static void update(ServerPlayer p,int form,int aim){
        if(form!=3||aim==0)throw new AssertionError("missing cone");
        of(p).aim=aim;update(p,form);
    }
    static void update(ServerPlayer p,int form){
        Trace t=of(p);t.reports++;
        if(t.active==form)return;
        if(t.active!=0)t.cancels++;
        if(form!=0)t.starts++;
        t.active=form;
    }
    static void release(ServerPlayer p,int form){
        Trace t=of(p);
        if(form!=2||t.active!=2)throw new AssertionError("release without orb windup");
        t.releases++;t.reports++;t.active=0;
    }
}
class FireBuild {
    int form,charge;
    boolean awake,recovering;
    Object combatCache;
    int[] timers=new int[6],ranks=new int[21];
    int lv(int i){return ranks[i];}
}
class FireMana {
    float value=100,speed=1,power=1,cdr=0;
    boolean veto;
    float mana(){return value;}
    float max(){return 100;}
    float power(){return power;}
    float speed(){return speed;}
    float cdr(){return cdr;}
    boolean spend(float n){if(veto||value<n)return false;value-=n;return true;}
    void give(float n){value+=n;}
}
class CritTrace {static class Meter {int crits;}}
class Raid {
    static final Raid INSTANCE=new Raid();
    static Raid of(ServerPlayer p){return INSTANCE;}
    static boolean valid(ServerPlayer p){return true;}
    CritTrace.Meter feedback=new CritTrace.Meter();
}
class Journey {
    enum Phase{COMBAT,OTHER}
    Phase phase(){return Phase.COMBAT;}
    int origin,node;
    int id(){return 2;}
    int node(){return node;}
}
class EmberCrypt {
    static Journey journey=new Journey();
    static Journey current(ServerLevel l){return journey;}
}
class Encounter {
    static boolean inCourt(Journey j,ServerPlayer p){return true;}
    static boolean tagged(Mob m,Journey j){return true;}
}
class Elements {
    static class Hit extends DamageSource{Skill k;Hit(ServerPlayer p,Skill k){super(null,p);this.k=k;}}
    static DamageSource source(ServerPlayer p,Skill k){return new Hit(p,k);}
}
enum Skill { FIRE,LIGHTNING }
class SkillBook {
    static SkillBook provider(){return null;}
    boolean impactParticles(ServerPlayer p,Skill k,double x,double y,double z,int n){return false;}
}
class ArcPacket{
    static int arcs;
    static void landed(ServerPlayer p,Journey j,Mob a,Mob b,int jump){arcs++;}
}
class ResonanceFX{static void play(ServerPlayer p,Kind k,double a,double b,double c,double d,double e,double f){}}
class ResonanceCombat{record Zone(double a,double b,double c,double d,double e,double f,double g){}}
class SpellFlash {
    static void cast(ServerPlayer p,Journey j,Mob m,Skill k,double a,double b,double c,double d){}
    static void impact(ServerPlayer p,Journey j,Mob m,Skill k){}
    static void resonance(ServerPlayer p,Kind k,ResonanceCombat.Zone z){}
}
class FireFightTest {
    static class Armor extends AttributeInstance {
        Map<UUID,AttributeModifier> modifiers=new HashMap<>();
        public void m_22118_(AttributeModifier x){if(modifiers.put(x.m_22209_(),x)!=null)throw new AssertionError("double armor penalty");}
        public void m_22120_(UUID id){modifiers.remove(id);}
        public AttributeModifier m_22111_(UUID id){return modifiers.get(id);}
        double amount(){return modifiers.values().stream().mapToDouble(AttributeModifier::m_22218_).sum();}
    }
    class Guard extends Mob {
        double x,z;
        int hits;float total;
        boolean live=true,immune,crit;
        final Armor armor=new Armor();
        final List<Float> dmg=new ArrayList<>();
        Guard(double a,double b){x=a;z=b;guards.add(this);}
        public double m_20185_(){return x;}
        public double m_20189_(){return z;}
        public boolean m_6084_(){return live;}
        public Level m_9236_(){return world;}
        public AttributeInstance m_21051_(Attribute a){require(a==Attributes.f_22284_);return armor;}
        public boolean m_6469_(DamageSource s,float n){
            require(s.m_7639_()==p&&n>0&&Float.isFinite(n));
            if(immune)return false;
            hits++;total+=n;dmg.add(n);
            if(crit)Raid.INSTANCE.feedback.crits++;
            return true;
        }
    }
    int particles;
    final ServerLevel world=new ServerLevel(){
        public <T extends ParticleOptions> int m_8767_(T type,double a,double b,double c,int n,double g,double h,double i,double j){
            require(Double.isFinite(a+b+c));particles++;return 0;
        }
    };
    final ServerPlayer p=new ServerPlayer(){public ServerLevel m_284548_(){return world;}};
    final FireCasting.Trace cast=FireCasting.of(p);
    final FireBuild b=new FireBuild();
    final FireMana mp=new FireMana();
    final List<Mob> guards=new ArrayList<>();
    final Guard first=new Guard(3,0);
    static void require(boolean v){if(!v)throw new AssertionError();}
    static void eq(double a,double b){if(Math.abs(a-b)>1e-3)throw new AssertionError("actual "+a+", expected "+b);}
    FireFightTest(int form){b.form=form;}
    FireFightTest card(int id,int n){b.ranks[id]=n;return this;}
    void step(int n){
        while(n-->0){
            particles=0;
            FireCombat.tick(p,b,mp,guards);
            require(particles<=26&&mp.value>=0&&b.charge>=0&&b.charge<=100);
        }
    }
    static void casting(){
        for(int form:new int[]{1,3,4}){
            FireFightTest t=new FireFightTest(form).card(9,3).card(10,3);
            t.b.awake=true;
            t.step(25);
            eq(t.cast.active,form);eq(t.cast.reports,25);eq(t.cast.starts,1);eq(t.cast.cancels,0);
            t.first.live=false;t.step(3);
            eq(t.cast.active,0);eq(t.cast.cancels,1);eq(t.cast.releases,0);
            t.first.live=true;t.step(8);eq(t.cast.starts,2);
            t.mp.value=0;t.step(1);eq(t.cast.active,0);eq(t.cast.cancels,2);
            t.mp.value=29;t.step(15);eq(t.cast.starts,2);
            t.mp.value=100;t.step(14);eq(t.cast.active,form);eq(t.cast.starts,3);
            t.mp.veto=true;t.step(4);eq(t.cast.active,0);eq(t.cast.cancels,3);
            t.mp.veto=false;t.step(5);eq(t.cast.active,form);
            FireCombat.clear(t.p,t.b);eq(t.cast.active,0);eq(t.cast.releases,0);
        }
        FireFightTest orb=new FireFightTest(2);orb.step(29);
        eq(orb.cast.active,2);eq(orb.cast.reports,29);eq(orb.cast.starts,1);
        orb.step(1);eq(orb.cast.active,0);eq(orb.cast.releases,1);eq(orb.cast.cancels,0);eq(orb.cast.reports,30);
        orb.step(29);orb.mp.veto=true;orb.step(1);
        eq(orb.cast.releases,1);eq(orb.cast.cancels,1);eq(orb.cast.active,0);eq(orb.mp.value,75);
        orb.mp.veto=false;orb.step(5);orb.mp.value=10;orb.step(1);
        eq(orb.cast.cancels,2);eq(orb.cast.active,0);eq(orb.b.charge,0);
        FireFightTest rapid=new FireFightTest(1).card(9,3).card(10,3);
        rapid.b.awake=true;rapid.mp.speed=4;rapid.step(16);
        eq(rapid.cast.reports,16);eq(rapid.cast.starts,1);eq(rapid.cast.active,1);
        FireFightTest basic=new FireFightTest(0);basic.step(30);
        eq(basic.cast.starts,0);eq(basic.cast.releases,0);eq(basic.cast.reports,30);
        System.out.println("PASS casting: channel continuity, one update per tick, free fallback, target loss, mana veto, orb release and clear");
    }
    public static void main(String[] args){
        casting();
        FireFightTest breath=new FireFightTest(3).card(9,3).card(10,3);
        breath.b.awake=true;breath.step(1);
        eq(breath.cast.aim,FireCasting.cone(-90,75,15));eq(breath.particles,1); // only the hit flash
        breath.first.x=0;breath.first.z=12;breath.step(4);
        eq(breath.cast.aim,FireCasting.cone(-90,75,15));
        breath.step(1);eq(breath.cast.aim,FireCasting.cone(0,75,15));
        eq(breath.first.total,10);eq(breath.mp.value,94.6);eq(breath.cast.starts,1);
        FireFightTest f=new FireFightTest(0);
        f.step(15);eq(f.first.total,6);f.step(1);eq(f.first.total,12);
        eq(f.mp.value,100);f.step(7);eq(f.first.total,14);
        f=new FireFightTest(1);
        f.mp.value=3;f.step(3);eq(f.first.total,4);eq(f.mp.value,0);require(f.b.recovering);
        f.mp.value=29;f.step(1);eq(f.mp.value,29);require(f.b.recovering);
        f.mp.value=30;f.step(13);eq(f.mp.value,27);require(!f.b.recovering);eq(f.first.total,10);
        f=new FireFightTest(1).card(13,3);
        f.first.crit=true;f.step(3);eq(f.mp.value,103);
        f=new FireFightTest(2);f.step(29);eq(f.first.total,0);eq(f.mp.value,100);require(f.b.charge>=96);
        f.step(1);eq(f.mp.value,75);eq(f.first.total,0);f.step(3);eq(f.first.total,45);
        f=new FireFightTest(2);f.mp.value=24;f.step(3);eq(f.first.total,6);require(f.b.recovering);
        f.mp.value=25;f.step(40);eq(f.mp.value,0);require(!f.b.recovering);f.step(1);require(f.b.recovering);
        f=new FireFightTest(2);f.step(20);f.first.live=false;f.step(20);eq(f.mp.value,100);eq(f.b.charge,0);
        f=new FireFightTest(3).card(12,3);
        Guard flank=f.new Guard(5,2);Guard behind=f.new Guard(-3,0);
        f.step(20);eq(f.mp.value,82);eq(f.first.total,20);eq(flank.total,20);eq(behind.total,0);
        eq(f.first.armor.amount(),-.30);FireCombat.clear(f.p,f.b);eq(f.first.armor.amount(),0);
        f=new FireFightTest(4);f.step(20);eq(f.mp.value,76);require(f.first.total>=20);
        f=new FireFightTest(0).card(14,1).card(15,1).card(18,1);
        f.new Guard(4,0);f.new Guard(5,0);f.new Guard(6,0);f.new Guard(7,0);
        f.mp.cdr=.5f;ArcPacket.arcs=0;f.step(3);eq(ArcPacket.arcs,4);eq(f.b.timers[0],30);eq(f.b.timers[1],40);
        eq(f.first.armor.amount(),-.2);f.step(29);eq(ArcPacket.arcs,4);
        f.step(10);eq(ArcPacket.arcs,8);f.guards.clear();f.step(100);eq(f.first.armor.amount(),0);
        f=new FireFightTest(0).card(16,1);f.first.immune=true;f.step(20);eq(f.b.timers[2],0);
        f.first.immune=false;f.step(9);eq(f.first.total,17);eq(f.b.timers[2],40);
        f=new FireFightTest(0).card(19,1);f.step(16);eq(f.first.total,12.9);
        f=new FireFightTest(0).card(17,3);f.step(10);eq(f.first.total,11);
        f=new FireFightTest(1).card(11,3);Guard second=f.new Guard(6,0);
        f.step(1);f.first.live=false;f.step(4);eq(second.total,4);
        for(int form=1;form<=4;form++){
            f=new FireFightTest(form);f.b.awake=true;
            for(int i=9;i<21;i++){f.card(i,i==20?1:3);require(!FireText.desc(form,i,3).isEmpty());}
            f.mp.speed=2.5f;f.mp.cdr=.9f;
            for(int i=0;i<19;i++)f.new Guard(3+i*.1,i%5-2);
            for(int t=0;t<300;t++){
                if(t%50==0)f.mp.value=100;
                f.step(1);
                if(t==100)EmberCrypt.journey.node++;
            }
            require(f.first.total>0);
            FireCombat.clear(f.p,f.b);
            for(Mob m:f.guards)eq(((Guard)m).armor.amount(),0);
        }
        System.out.println("PASS FireCombat: mana switching, attack timings, effects, armor, crit, chain caps, cancellation, four awakened stress cases");
    }
}
JAVA
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -proc:none -source 17 -target 17 -cp reference/base.jar:source/build/api -d "$dir" "$dir/FireFightTest.java" work/combat/src/io/embercrypt/*.java
java -Xverify:all -cp "$dir":reference/base.jar:source/build/api io.embercrypt.FireFightTest
