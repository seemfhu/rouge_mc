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
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.network.PacketDistributor;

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
    int[] timers=new int[6],levels=new int[21];
    int lv(int i){return levels[i];}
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
    static MagicSchool provider(){return null;}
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
        public List<ServerPlayer> m_6907_(){return List.of(p);}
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
    FireFightTest card(int id,int n){b.levels[id]=n;return this;}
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
    static void rates()throws ReflectiveOperationException{
        // Observe releases from the scheduler, not hits: rage can legitimately miss.
        for(int form=0;form<=4;form++)for(float speed:new float[]{1,1.5f})for(int rage=0;rage<=1;rage++){
            var f=new FireFightTest(form).card(20,rage);
            f.mp.speed=speed;
            double cost=0;
            for(int i=0;i<300;i++){
                f.mp.value=100;f.step(1);cost+=100-f.mp.value;
            }
            var r=FireRates.of(form,f.b.levels,f.mp.speed,FireCombat.streak(f.b));
            double mult=rage>0?1.6:1;
            double expected=switch(form){
                case 1->20*mult/speed;
                case 2->25*20./(speed==1?30:20);
                case 3->18*mult/speed;
                case 4->24*mult/speed;
                default->0;
            };
            eq(expected,cost/15);eq(expected,r.costPerSecond());
            eq(r.attack(),mult);
            if(form==0){eq(r.rate(),20*mult/13);require(Double.isInfinite(r.sustain(0,0)));continue;}
            if(form==2){eq(f.cast.releases,r.rate()*15);eq(r.windupTicks(),speed==1?30:20);}
            else {
                var state=f.b.combatCache;
                var count=state.getClass().getDeclaredField("shotCount");
                count.setAccessible(true);
                eq(count.getInt(state),r.rate()*15);
                eq(r.rate(),mult*(form==1?20./3:form==3?4:10));
            }
            eq(r.sustain(100,2),100/(expected-2));
            require(Double.isInfinite(r.sustain(100,100)));
            eq(r.sustain(0,2),0);
        }
        var warm=new FireFightTest(1).card(10,3);
        warm.step(41);eq(FireCombat.streak(warm.b),41);
        var hot=FireRates.of(1,warm.b.levels,1,41);
        eq(hot.costPerSecond(),29);
        warm.first.live=false;warm.step(1);eq(FireCombat.streak(warm.b),0);
        var dense=new FireFightTest(4).card(9,3).card(20,1);
        dense.step(20);eq(dense.mp.value,100-24*1.6);
        eq(FireRates.of(4,dense.b.levels,1,1).rate(),19*1.6);
        var heavy=new FireFightTest(2).card(13,3).card(20,1);
        heavy.mp.speed=1.5f;heavy.step(28);eq(heavy.cast.releases,0);
        heavy.step(1);eq(heavy.cast.releases,1);
        var echo=new FireFightTest(3).card(14,1).card(16,1);
        echo.mp.cdr=.3f;echo.step(1);eq(echo.b.timers[0],42);eq(echo.b.timers[2],28);
        for(int form:new int[]{1,3,4}){
            var fallback=new FireFightTest(form);
            fallback.mp.value=0;fallback.step(1);fallback.mp.value=31;
            fallback.step(12);eq(fallback.mp.value,31);eq(fallback.cast.active,0);
            fallback.step(1);require(fallback.mp.value<31);eq(fallback.cast.active,form);
        }
        System.out.println("PASS FireRates: 20 controlled 15s trials, haste, rage, costs, effective ICDs, warm-up and free-arrow recovery");
    }
    static class Wire extends FriendlyByteBuf{
        final ArrayDeque<Integer> values=new ArrayDeque<>();
        public FriendlyByteBuf m_130130_(int n){values.add(n);return this;}
        public int m_130242_(){return values.remove();}
    }
    static class Visuals extends SimpleChannel{
        int packets;
        int[] counts=new int[5];
        @Override public <M> void send(PacketDistributor.PacketTarget t,M payload){
            var packet=(FireTrails.Batch)payload;
            Wire wire=new Wire();
            packet.write(wire);
            var copy=FireTrails.Batch.read(wire);
            require(wire.values.isEmpty()&&copy.room()==2&&copy.traces().size()==packet.traces().size());
            packets++;
            for(int i=0;i<copy.traces().size();i++){
                var u=packet.traces().get(i);var v=copy.traces().get(i);
                require(u.id()==v.id()&&u.kind()==v.kind());
                double max=.5/256;
                require(Math.abs(u.x0()-v.x0())<=max&&Math.abs(u.y0()-v.y0())<=max&&Math.abs(u.z0()-v.z0())<=max);
                require(Math.abs(u.x()-v.x())<=max&&Math.abs(u.y()-v.y())<=max&&Math.abs(u.z()-v.z())<=max);
                counts[v.kind()]++;
            }
        }
    }
    static void effects(){
        var wire=new Visuals();
        FireTrails.register(wire);
        for(int form:new int[]{0,1,2,3,4}){
            var f=new FireFightTest(form);
            int start=wire.packets;Arrays.fill(wire.counts,0);
            f.step(38);
            require(wire.packets-start<=38);
            if(form==0||form==4)require(wire.counts[0]>0&&wire.counts[1]==0);
            if(form==1)require(wire.counts[1]>0&&wire.counts[0]==0);
            if(form==2)require(wire.counts[2]>0&&wire.counts[4]==1);
            if(form==3)require(wire.counts[3]>0&&wire.counts[1]==0);
        }
        var f=new FireFightTest(0).card(14,1);
        f.step(3);eq(f.first.hits,2);eq(f.first.total,12);
        var packed=new FireTrails(-20,55,24999990);
        for(int n=1;n<=105;n++)packed.add(n,0,-20.1,55.349,24999990.75,-22.971,54.56,24999989.493);
        int before=wire.counts[0];packed.send(f.p,EmberCrypt.journey);eq(wire.counts[0]-before,96);
        for(int count:new int[]{-1,0,97}){
            var buf=new Wire();
            for(int k=0;k<6;k++)buf.m_130130_(0);
            buf.m_130130_(count);
            try{FireTrails.Batch.read(buf);throw new AssertionError("oversize");}
            catch(IllegalArgumentException expected){}
        }
        System.out.println("PASS visual transport: same-tick batching, packed negative and large coordinates, caps, model selection and single damage path");
    }
    public static void main(String[] args)throws Exception{
        rates();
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
        effects();
        System.out.println("PASS FireCombat: mana switching, attack timings, effects, armor, crit, chain caps, cancellation, four awakened stress cases");
    }
}
JAVA
src=()
if [ -z "${1:-}" ];then src+=(work/combat/src/io/embercrypt/*.java); fi
cp="${1:-reference/base.jar}:source/build/api"
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -proc:none -source 17 -target 17 -cp "$cp" -d "$dir" "$dir/FireFightTest.java" "${src[@]}"
java -Xverify:all -cp "$dir:$cp" io.embercrypt.FireFightTest
