package io.embercrypt;

import io.embercrypt.BlessingCritTest.Direct;
import io.embercrypt.BlessingCritTest.Water;
import io.embercrypt.VaultNet.ImpactCue;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import static io.embercrypt.CombatTest.*;
import static io.embercrypt.VaultNet.ImpactKind.*;

/** Exercise the server listeners and the real packet codec with a two-player court. */
public final class CombatImpactTest {
    private static final class Recipient extends PacketDistributor.PacketTarget {
        final ServerPlayer player;
        Recipient(ServerPlayer p){player=p;}
    }
    private static final class Link extends SimpleChannel {
        final Map<ServerPlayer,ImpactCue> sent=new IdentityHashMap<>();
        public <M> void send(PacketDistributor.PacketTarget target,M packet){
            if(!(packet instanceof ImpactCue cue))return;
            check(target instanceof Recipient,"impact must use the owner-only packet distributor");
            var wire=new FormationBookTest.Wire();
            cue.encode(wire);
            var decoded=ImpactCue.read(wire);
            check(wire.data.isEmpty()&&cue.equals(decoded),"impact packet round trip");
            check(sent.put(((Recipient)target).player,decoded)==null,"one cue per diver per tick");
        }
    }
    private static final class Diver extends User {
        final int id;
        Diver(int id){this.id=id;x=z=.5;y=97;}
        public int m_19879_(){return id;}
        public Level m_9236_(){return place;}
        public void m_5706_(Entity victim){
            var mob=(Mob)victim;
            var source=new Direct(this);
            var attack=new LivingAttackEvent(mob,source,6);
            DamageRules.protect(attack);
            check(!attack.isCanceled()&&source.rapid,"authorized melee strike");
            damage(mob,source,6);
        }
        void strike(Mob victim,Weapon weapon){
            var k=Raid.of(this).kit;
            k.blessings.activate(weapon);
            held=BlessingCritTest.gear(weapon==Weapon.AXE?new AxeItem():new SwordItem());
            var stats=CombatStats.of(k,weapon,6,2,0,false);
            DamageRules.strike(this,victim,DamageRules.Hit.roll(stats,k,run,99));
        }
    }
    private static final Diver a=new Diver(101),b=new Diver(102);
    private static final Water city=new Water(){
        public List<ServerPlayer> m_6907_(){return List.of(a,b);}
    };
    private static final Link link=new Link();
    private static Journey run;
    private static Mob guard(Bestiary kind,double dx,double dz,int room,int origin,int node){
        var m=new Marked(1+city.guards.size(),.5+dx,room,true){
            public double m_20189_(){return .5+dz;}
            public Set<String> m_19880_(){
                return Set.of(tag,"ec_run_"+origin,"ec_node_"+node,"ec_duel_"+kind.ordinal());
            }
        };
        m.world=city;city.guards.add(m);return m;
    }
    private static Mob guard(Bestiary kind,double dx,double dz){
        return guard(kind,dx,dz,run.id(),run.origin,run.node());
    }
    private static ImpactCue cue(VaultNet.ImpactKind kind,int bearing){
        return new ImpactCue(run.origin,run.seed(),run.id(),run.node(),kind,bearing);
    }
    private static void rejectPacket(int kind,int bearing){
        var wire=new FormationBookTest.Wire();
        for(int n:new int[]{run.origin,run.seed(),run.id(),run.node(),kind,bearing})wire.m_130130_(n);
        try{ImpactCue.read(wire);throw new AssertionError("invalid impact packet accepted");}
        catch(IllegalArgumentException expected){}
    }
    private static LivingDamageEvent damage(LivingEntity victim,DamageSource source,float amount){
        var event=new LivingDamageEvent(victim,source,amount);
        CritTrace.settle(event);
        CombatImpact.landed(event);
        return event;
    }
    private static void finish(ImpactCue first,ImpactCue second){
        var tick=new TickEvent.ServerTickEvent();
        tick.phase=TickEvent.Phase.START;
        CombatImpact.flush(tick);
        check(link.sent.isEmpty(),"defer until all damage listeners have run");
        tick.phase=TickEvent.Phase.END;
        CritTrace.cleanup(tick);
        CombatImpact.flush(tick);
        check(link.sent.size()==(first==null?0:1)+(second==null?0:1)
              &&Objects.equals(first,link.sent.get(a))&&Objects.equals(second,link.sent.get(b)),
              "expected "+first+" / "+second+", got "+link.sent.get(a)+" / "+link.sent.get(b));
        link.sent.clear();city.time++;
    }
    private static void critical(Mob victim,boolean nativeRoll){
        var source=Elements.source(a,Skill.LIGHTNING);
        var hurt=new LivingHurtEvent(victim,source,10);
        CritTrace.track(hurt,Raid.of(a).feedback,nativeRoll,nativeRoll?1:2);
        if(nativeRoll){
            CritTrace.beforeRoll(hurt);hurt.setAmount(20);CritTrace.afterRoll(hurt);
        }
        var event=new LivingDamageEvent(victim,source,20);
        CritTrace.settle(event);
        if(nativeRoll)approx(CritTrace.display(event,0),2);
        CombatImpact.landed(event);
        if(!nativeRoll)approx(CritTrace.display(event,0),2);
        approx(CritTrace.display(event,0),0);
        approx(event.getAmount(),20);
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        var channel=VaultNet.class.getDeclaredField("channel");
        channel.setAccessible(true);channel.set(null,link);
        PacketDistributor.PLAYER=new PacketDistributor<ServerPlayer>(){
            public PacketTarget with(Supplier<ServerPlayer> player){return new Recipient(player.get());}
        };
        city.id=RuntimeTest.vault.id;a.place=b.place=city;
        run=EmberCrypt.session(city);
        check(run.modern()&&run.phase()==Journey.Phase.COMBAT,"active water combat fixture");
        rejectPacket(-1,0);rejectPacket(VaultNet.ImpactKind.values().length,0);
        rejectPacket(0,-1);rejectPacket(0,256);
        var east=guard(Bestiary.BLADE,3,0);
        var south=guard(Bestiary.ARCHER,0,3);
        var west=guard(Bestiary.LOCKKEEPER,-3,0);
        var north=guard(Bestiary.LUNAR,0,-3);
        Raid.of(b).kit.blessings.activate(Weapon.BOW);
        a.strike(east,Weapon.SWORD);
        damage(south,arrow(b,new Arrow(city,b)),5);
        finish(cue(STRIKE,0),cue(LIGHT,64));
        a.strike(west,Weapon.AXE);
        finish(cue(HEAVY,128),null);
        Raid.of(a).kit.blessings.activate(Weapon.SPELL);
        var spell=Elements.source(a,Skill.ARCANE);
        damage(north,spell,15.99f);
        finish(cue(LIGHT,192),null);
        damage(south,spell,16);
        finish(cue(HEAVY,64),null);
        damage(north,spell,3);damage(east,spell,7);damage(south,spell,4);
        finish(cue(LIGHT,0),null);
        critical(west,true);
        for(int i=0;i<48;i++)damage(east,spell,3);
        damage(b,new Direct(south),4);
        finish(cue(CRIT,128),cue(HURT,64));
        damage(east,spell,16);
        critical(north,false);
        damage(b,new Direct(west),5);
        finish(cue(CRIT,192),cue(HURT,128));
        damage(a,new Direct(east),3);
        damage(a,new Direct(north),6);
        damage(west,spell,40);
        finish(cue(BOSS,192),null);
        finish(null,null);

        var canceled=new LivingDamageEvent(east,spell,12);
        canceled.setCanceled(true);CombatImpact.landed(canceled);
        damage(a,new Direct(north),8).setCanceled(true);
        damage(south,spell,32).setAmount(0);
        for(float n:new float[]{0,-1,Float.NaN,Float.POSITIVE_INFINITY})damage(east,spell,n);
        damage(east,new DamageSource(),6);
        damage(a,new Direct(b),5);
        finish(null,null);
        damage(east,spell,3);
        damage(a,new Direct(north),7).setCanceled(true);
        finish(cue(LIGHT,0),null);
        for(int i=0;i<3;i++){
            var other=guard(Bestiary.BLADE,3,0,run.id()+(i==0?1:0),
                    run.origin+(i==1?1:0),run.node()+(i==2?1:0));
            damage(other,spell,8);damage(b,new Direct(other),5);
        }
        a.x=100;damage(south,spell,5);
        a.x=.5;finish(null,null);
        damage(south,spell,8);
        a.place=RuntimeTest.over;
        finish(null,null);
        damage(south,spell,7);
        a.place=city;finish(null,null);
        System.out.println("Pass: private directional impact packets, melee, ranged, spells, both crit paths, number ordering, guard and boss hits, late vetoes, tick merge and court filters.");
    }
}
