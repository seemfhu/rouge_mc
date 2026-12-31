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
    int[] timers=new int[8],levels=new int[33];
    int lv(int i){return levels[i];}
}
class FireLedger {
    static final Map<Integer,Integer> counts=new TreeMap<>();
    static boolean hit(ServerPlayer p,FireBuild b,Mob m,DamageSource source,float amount,int id){
        boolean accepted=m.m_6469_(source,amount);
        if(accepted)counts.merge(id,1,Integer::sum);
        return accepted;
    }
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
class Arena {static int height(int room){return -1;}}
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
        int hits,lightning,allied;float total,fall;double pull;
        ServerPlayer ally;
        boolean live=true,immune,crit;
        final Armor armor=new Armor();
        final List<Float> dmg=new ArrayList<>();
        Guard(double a,double b){x=a;z=b;guards.add(this);}
        public double m_20185_(){return x;}
        public double m_20186_(){return fall;}
        public void m_20334_(double x,double y,double z){pull=x;}
        public double m_20189_(){return z;}
        public boolean m_6084_(){return live;}
        public Level m_9236_(){return world;}
        public AttributeInstance m_21051_(Attribute a){require(a==Attributes.f_22284_);return armor;}
        public boolean m_6469_(DamageSource s,float n){
            require((s.m_7639_()==p||ally!=null&&s.m_7639_()==ally)&&n>0&&Float.isFinite(n));
            if(s.m_7639_()==ally)allied++;
            if(immune)return false;
            hits++;total+=n;dmg.add(n);if(((Elements.Hit)s).k==Skill.LIGHTNING)lightning++;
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
    FireFightTest card(int id,int n){b.levels[id]=n;if(id==21)b.awake=n>0;return this;}
    void step(int n){
        while(n-->0){
            particles=0;
            FireCombat.tick(p,b,mp,guards);
            require(particles<=26&&mp.value>=0&&b.charge>=0&&b.charge<=100);
        }
    }
    static void casting(){
        for(int form:new int[]{1,3,4}){
            FireFightTest t=new FireFightTest(form).card(9,1).card(10,1);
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
        FireFightTest orb=new FireFightTest(2);orb.step(23);
        eq(orb.cast.active,2);eq(orb.cast.reports,23);eq(orb.cast.starts,1);
        orb.step(1);eq(orb.cast.active,0);eq(orb.cast.releases,1);eq(orb.cast.cancels,0);eq(orb.cast.reports,24);
        orb.step(29);orb.mp.veto=true;orb.step(1);
        eq(orb.cast.releases,1);eq(orb.cast.cancels,1);eq(orb.cast.active,0);eq(orb.mp.value,75);
        orb.mp.veto=false;orb.step(5);orb.mp.value=10;orb.step(1);
        eq(orb.cast.cancels,2);eq(orb.cast.active,0);eq(orb.b.charge,0);
        FireFightTest rapid=new FireFightTest(1).card(9,1).card(10,1);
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
            var r=FireRates.of(form,f.b.levels,f.mp.speed,FireCombat.streak(f.b),f.mp.cdr);
            double mult=rage>0&&form==1?1.6:1;
            double expected=switch(form){
                case 1->20*mult/speed;
                case 2->25*20./(speed==1?30:22);
                case 3->18*mult/speed;
                case 4->24*mult/speed;
                default->0;
            };
            if(form==2)eq(cost/25,f.cast.releases);else eq(expected,cost/15);
            eq(expected,r.costPerSecond());
            eq(r.attack(),mult);
            if(form==0){eq(r.rate(),20*mult/13);require(Double.isInfinite(r.sustain(0,0)));continue;}
            if(form==2){
                eq(f.cast.releases,speed==1?10:13);eq(r.windupTicks(),speed==1?24:16);eq(r.cooldownTicks(),6);
            }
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
        var warm=new FireFightTest(1).card(10,1);
        warm.step(41);eq(FireCombat.streak(warm.b),41);
        var hot=FireRates.of(1,warm.b.levels,1,41,0);
        eq(hot.costPerSecond(),29);
        warm.first.live=false;warm.step(1);eq(FireCombat.streak(warm.b),0);
        var dense=new FireFightTest(4).card(9,1).card(20,1).card(27,1);
        dense.step(20);eq(dense.mp.value,100-24*1.2);
        eq(FireRates.of(4,dense.b.levels,1,1,0).rate(),16*1.2);
        eq(FireRates.active(1,dense.b.levels,1,1,.25f,true).rate(),20*1.8/9.75);
        eq(FireRates.active(4,dense.b.levels,1,1,.25f,true).rate(),20*1.2/9.75);
        eq(FireRates.of(0,dense.b.levels,1,1,.9f).rate(),5);
        var bolt=new FireFightTest(0);bolt.mp.cdr=.25f;bolt.step(13);eq(bolt.first.dmg.size(),2);
        var orb=new FireFightTest(2);orb.mp.cdr=.25f;orb.mp.speed=1.4f;
        orb.step(17);eq(orb.cast.releases,0);orb.step(1);eq(orb.cast.releases,1);
        orb.step(5);eq(orb.cast.active,0);orb.step(17);eq(orb.cast.releases,1);
        orb.step(1);eq(orb.cast.releases,2);
        var heavy=new FireFightTest(2).card(13,1).card(20,1);
        heavy.mp.speed=1.5f;heavy.step(20);eq(heavy.cast.releases,0);
        heavy.step(1);eq(heavy.cast.releases,1);
        var echo=new FireFightTest(3).card(14,1).card(16,1);
        echo.mp.cdr=.3f;echo.step(1);eq(echo.b.timers[0],56);eq(echo.b.timers[2],42);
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
        int[] counts=new int[16];
        FireTrails.Trace lastField,lastStrike,lastOrb,lastGather;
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
                if(v.kind()==FireTrails.FIELD)lastField=v;
                if(v.kind()==FireTrails.STRIKE)lastStrike=v;
                if(v.kind()==FireTrails.ORB)lastOrb=v;
                if(v.kind()==FireTrails.GATHER)lastGather=v;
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
            if(form==2)require(wire.counts[FireTrails.ORB]>0&&wire.counts[4]==1);
            if(form==3)require(wire.counts[3]>0&&wire.counts[1]==0);
        }
        var f=new FireFightTest(0).card(14,1);
        f.step(3);eq(f.first.hits,1);eq(f.first.total,6);
        f.step(5);eq(f.first.hits,2);eq(f.first.total,24);
        eq(wire.counts[FireTrails.CLOUD],1);eq(wire.counts[FireTrails.STRIKE],1);eq(wire.counts[FireTrails.WARN],1);
        eq(wire.lastStrike.x(),3);eq(wire.lastStrike.y(),.0390625);
        Arrays.fill(wire.counts,0);
        f=new FireFightTest(0).card(14,3).card(17,3).card(18,3);
        f.first.fall=4;f.step(29);eq(f.first.lightning,3);
        eq(wire.counts[FireTrails.CLOUD],1);eq(wire.counts[FireTrails.STRIKE],3);eq(wire.counts[FireTrails.WARN],3);
        require(wire.counts[FireTrails.MAGMA]>0&&wire.counts[FireTrails.FIELD]>=4);
        eq(wire.lastField.y(),.0390625);eq(wire.lastStrike.y(),.0390625);
        f=new FireFightTest(0).card(22,3).card(19,3).card(23,3);
        f.step(43);require(wire.counts[FireTrails.SMALL]>0&&wire.counts[FireTrails.SLASH]==2&&wire.counts[FireTrails.VORTEX]==1);
        f=new FireFightTest(0).card(15,3);
        f.step(14);eq(wire.counts[FireTrails.SURGE],2);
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
    static void fusion(){
        int[] cards={9,10,11,12,21};
        for(int n=1;n<=5;n++){
            FireLedger.counts.clear();
            var wire=new Visuals();
            FireTrails.register(wire);
            var f=new FireFightTest(2).card(13,1).card(32,1);
            for(int j=0;j<n;j++)f.card(cards[j],1);
            double radius=6.5+n*.5;
            eq(FireRates.radius(f.b.levels),radius);
            eq(FireRates.layers(f.b.levels),n);
            var inside=f.new Guard(f.first.x+radius-.05,0);
            var outside=f.new Guard(f.first.x+radius+.05,0);
            int boss=Arrays.stream(Bestiary.values()).filter(e->e.rank==Bestiary.Rank.BOSS).findFirst().orElseThrow().ordinal();
            var fixed=f.new Guard(f.first.x+1,0){
                @Override public Set<String> m_19880_(){return Set.of("ec_duel_"+boss);}
            };
            // Only the primary target is in range at the start.
            inside.live=outside.live=false;f.step(1);inside.live=outside.live=true;
            int serial=wire.lastOrb.id()>>>8;
            int size=wire.lastOrb.id()&255;
            require(wire.lastOrb.y()>2.4&&size<32);
            for(int i=1;i<32;i++){
                f.step(1);
                var t=wire.lastOrb;
                require((t.id()>>>8)==serial&&(t.id()&255)>=size);
                size=t.id()&255;
                eq(wire.lastGather.x(),f.first.x);
                eq(f.first.total+inside.total+outside.total,0);
            }
            eq(f.mp.value,75);eq(f.cast.releases,1);
            eq(size,Math.round(radius*.28*64));
            eq((wire.lastGather.id()>>>8)&255,Math.round(16*radius));
            require(inside.pull<0&&outside.pull==0&&fixed.pull==0&&fixed.total==0);
            var before=wire.lastOrb;
            f.step(1);
            eq(wire.lastOrb.y0(),before.y());eq(wire.lastOrb.id(),before.id());
            f.step(17);
            eq(f.first.total,(45+12*n)*1.75);eq(inside.total,f.first.total);eq(outside.total,0);
            eq(wire.counts[FireTrails.BLAST],1);eq(wire.counts[FireTrails.FIELD],0);
            require(FireLedger.counts.equals(Map.of(-3,3)));
        }
        FireLedger.counts.clear();
        var wire=new Visuals();FireTrails.register(wire);
        var f=new FireFightTest(2).card(9,1).card(10,1).card(12,1).card(29,1);
        f.step(24);eq(wire.lastOrb.id()&255,Math.round(.28*7*64));f.step(26);
        require(FireLedger.counts.keySet().containsAll(List.of(-3,10,12,29,-6)));
        eq(wire.counts[FireTrails.GATHER],0);
        f=new FireFightTest(2).card(13,1).card(9,1).card(32,1);
        f.step(10);int frames=wire.counts[FireTrails.ORB],fields=wire.counts[FireTrails.GATHER];
        f.first.live=false;f.step(30);
        eq(wire.counts[FireTrails.ORB],frames);eq(wire.counts[FireTrails.GATHER],fields);
        eq(f.mp.value,100);eq(f.cast.releases,0);
        System.out.println("PASS charged orb: stable overhead-to-flight path, 5 sizes, non-damaging pull, cancellation, dormant talents, ledger sources");
    }
    static void ownership(){
        // Two different clocks, one server level, and exactly the same target.
        var host=new FireFightTest(0).card(14,3);
        var ally=new ServerPlayer(){public ServerLevel m_284548_(){return host.world;}};
        var other=new FireBuild();other.levels[14]=3;
        var mana=new FireMana();mana.power=2;mana.cdr=.5f;
        host.first.crit=true;host.first.ally=ally;
        int crits=Raid.INSTANCE.feedback.crits;
        for(int i=0;i<8;i++){
            host.step(1);
            FireCombat.tick(ally,other,mana,host.guards);
        }
        eq(host.first.total,(6+18)*3);
        eq(host.b.timers[0],75);eq(other.timers[0],35);
        eq(host.first.hits,4);eq(host.first.lightning,2);eq(host.first.allied,2);
        eq(Raid.INSTANCE.feedback.crits-crits,4);
        FireCombat.clear(host.p,host.b);
        for(int i=0;i<20;i++)FireCombat.tick(ally,other,mana,host.guards);
        eq(host.first.lightning,4);eq(host.first.hits-host.first.allied,2);
        eq(Raid.INSTANCE.feedback.crits-crits,host.first.hits);
        FireCombat.clear(ally,other);
        // Stacking is per owner. No shots remain in flight after t63.
        for(int engraved=0;engraved<=1;engraved++){
            var test=new FireFightTest(1).card(26,engraved);
            test.mp.speed=4;test.step(62);
            int count=test.first.hits;
            test.step(1);eq(test.first.dmg.get(count),engraved==0?10:15);
            test.first.x=21;count=test.first.hits;
            test.step(140);eq(test.first.hits-count,engraved==0?4:6);
        }
        System.out.println("PASS ownership: shared enemy, per-caster damage and cooldown, crit hook, cleanup, 10/15 burn stacks and 4/6s lifetimes");
    }
    public static void main(String[] args)throws Exception{
        ownership();
        rates();
        casting();
        FireFightTest breath=new FireFightTest(3).card(9,1).card(10,1);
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
        f=new FireFightTest(1).card(13,1);
        f.step(3);eq(f.first.total,18);
        f=new FireFightTest(2);f.step(23);eq(f.first.total,0);eq(f.mp.value,100);require(f.b.charge>=95);
        f.step(1);eq(f.mp.value,75);eq(f.first.total,0);f.step(3);eq(f.first.total,45);
        f=new FireFightTest(2);f.mp.value=24;f.step(3);eq(f.first.total,6);require(f.b.recovering);
        f.mp.value=25;f.step(34);eq(f.mp.value,0);require(!f.b.recovering);f.step(1);require(f.b.recovering);
        f=new FireFightTest(2);f.step(20);f.first.live=false;f.step(20);eq(f.mp.value,100);eq(f.b.charge,0);
        f=new FireFightTest(3).card(12,1);
        Guard flank=f.new Guard(5,2);Guard behind=f.new Guard(-3,0);
        f.step(20);eq(f.mp.value,82);eq(f.first.total,20);eq(flank.total,20);eq(behind.total,0);
        eq(f.first.armor.amount(),-.30);FireCombat.clear(f.p,f.b);eq(f.first.armor.amount(),0);
        f=new FireFightTest(4);f.step(20);eq(f.mp.value,76);require(f.first.total>=20);
        f=new FireFightTest(0).card(14,3).card(15,3);
        var next=f.new Guard(6,0);
        f.mp.cdr=.5f;ArcPacket.arcs=0;f.step(3);eq(f.b.timers[0],40);eq(f.b.timers[1],50);
        eq(f.first.armor.amount(),-.2);f.step(4);eq(f.first.lightning,0);
        f.step(1);eq(f.first.lightning,1);eq(next.lightning,0);
        f.step(10);eq(f.first.lightning,1);eq(next.lightning,1);
        f.step(10);eq(f.first.lightning,2);eq(next.lightning,1);eq(ArcPacket.arcs,0);
        f.guards.clear();f.step(100);eq(f.first.armor.amount(),0);
        f=new FireFightTest(0).card(14,3);
        f.step(3);f.first.live=false;var bystander=f.new Guard(4,0);
        f.step(5);eq(bystander.lightning,1);EmberCrypt.journey.node++;
        f.step(25);eq(bystander.lightning,1);
        f=new FireFightTest(0).card(16,1);f.first.immune=true;f.step(20);eq(f.b.timers[2],0);
        f.first.immune=false;f.step(9);eq(f.first.total,17);eq(f.b.timers[2],60);
        f=new FireFightTest(0).card(19,3);var opposite=f.new Guard(-3,0);f.step(1);
        eq(f.first.total,16);eq(opposite.total,16);require(f.first.pull>0&&opposite.pull<0);
        f=new FireFightTest(0).card(22,2);f.step(4);require(f.first.pull==0); // target at well centre
        var pulled=f.new Guard(5,0);f.step(3);require(pulled.pull<0);
        f.step(6);eq(pulled.total,18);
        f=new FireFightTest(0).card(17,3);f.step(10);eq(f.first.total,11);
        f=new FireFightTest(1).card(11,1);Guard second=f.new Guard(6,0);
        f.step(1);f.first.live=false;f.step(4);eq(second.total,4);
        f=new FireFightTest(2).card(29,1);f.step(27);eq(f.first.total,45);f.step(16);eq(f.first.total,76.5);
        f=new FireFightTest(3).card(30,1);f.first.x=1;f.step(1);eq(f.first.total,7.5);
        f=new FireFightTest(4).card(31,1);f.step(34);require(f.first.dmg.contains(12f));
        for(int form=1;form<=4;form++)for(int id:new int[]{9,10,11,12,13,21}){
            require(!FireText.name(form,id).isBlank()&&!FireText.desc(form,id,1).isBlank());
            var t=new FireFightTest(form).card(id,1);t.step(65);
            require(t.first.total>0);
        }
        for(int id:new int[]{14,15,16,17,18,19,22,23})for(int rank=1;rank<=3;rank++){
            require(!FireText.name(0,id).isBlank()&&!FireText.desc(0,id,rank).isBlank());
            var t=new FireFightTest(0).card(id,rank);t.step(29);
            require(t.first.total>14);
        }
        for(int form=1;form<=4;form++){
            f=new FireFightTest(form);f.b.awake=true;
            for(int i=9;i<32;i++)f.card(i,FireText.seconds(i)>0?3:1);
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
        effects();fusion();
        System.out.println("PASS FireCombat: mana switching, attack timings, effects, armor, crit, 24 talents, 24 echo ranks, storm ownership, gravity, cancellation, four full-build stress cases");
    }
}
JAVA
src=()
if [ -z "${1:-}" ];then src+=(work/combat/src/io/embercrypt/*.java); fi
cp="${1:-reference/base.jar}:source/build/api"
java -XX:TieredStopAtLevel=1 -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -proc:none -source 17 -target 17 -cp "$cp" -d "$dir" "$dir/FireFightTest.java" "${src[@]}"
java -Xverify:all -cp "$dir:$cp" io.embercrypt.FireFightTest
