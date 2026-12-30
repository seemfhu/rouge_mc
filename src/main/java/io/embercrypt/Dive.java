package io.embercrypt;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import static io.embercrypt.Blessings.Card.*;
import static io.embercrypt.Journey.Phase.*;
import static java.lang.Math.*;

/** Per-player controller for the water campaign. No client action can set a hit or grant a rank. */
final class Dive {
    final Loadout gear=new Loadout();
    private final Kit kit;
    private final Blessings build;
    private final CompoundTag data;
    private VaultNet.Water panel;
    private VaultNet.Frame last;
    private int strikes;
    private record Impact(Mob mob,Weapon weapon){}
    private final Deque<Impact> hits=new ArrayDeque<>();
    private final List<Bolt> bolts=new ArrayList<>();
    private static final class Bolt {
        final Mob target;
        double x,y,z;
        int age;
        Bolt(ServerPlayer p,Mob m){
            target=m;x=p.m_20185_();y=p.m_20188_()-.24;z=p.m_20189_();
        }
    }
    Dive(ServerPlayer p,Kit kit,CompoundTag data,int origin){
        this.kit=kit;this.data=data;build=kit.blessings;
        build.bind(data);gear.bind(p,origin);build.activate(gear.weapon());
        kit.hunt=data.m_128451_("manual")==0;
        kit.offer=-1;
    }
    void action(ServerPlayer p,VaultNet.Action msg){
        if(msg.key()==VaultNet.EQUIP){
            if(kit.offer==-1&&gear.choose(p,msg.argument())){
                build.equip(gear.weapon(),gear.bookSlots());
                kit.offer=build.token();panel=null;
            }
        }else if(msg.key()==VaultNet.HUNT){
            if(kit.offer==0&&(msg.argument()==0||msg.argument()==1)){
                kit.hunt=msg.argument()==1;data.m_128405_("manual",kit.hunt?0:1);
            }
        }else if(kit.offer>0&&msg.argument()==kit.offer&&build.choose(kit.offer,msg.key())){
            kit.offer=0;panel=null;
        }
    }
    void kill(ServerPlayer p){
        build.kill();kit.kills++;
        if(build.rank(MEND)>0)p.m_5634_(build.rank(MEND));
    }
    private void settle(ServerPlayer p,Journey run){
        int floor=run.id()/3,n=run.node();
        if(!Moon.cleared(run.visited(),n))return;
        if(n==Moon.MARKET){
            int mask=data.m_128451_("market");
            if((mask&(1<<floor))==0){
                data.m_128405_("market",mask|(1<<floor));p.m_5634_(p.m_21233_());
            }
        }else if(run.role().fight()){
            boolean elite=Moon.gate(n)&&Moon.gates(run.visited())==2&&Moon.first(run.visited())!=n;
            if(build.clear(floor,n,elite||n==Moon.BOSS)){
                if(n==Moon.BOSS&&Moon.gates(run.visited())==1)for(int i=0;i<Blessings.GOAL;i++)build.kill();
                p.m_5634_(n==Moon.BOSS?6:2);
            }
        }
    }
    boolean prepare(ServerPlayer p,Journey run){
        if(run.phase()==COMPLETE){
            kit.offer=0;hits.clear();bolts.clear();return true;
        }
        boolean ready=gear.maintain(p);
        if(!ready){
            kit.offer=-1;build.activate(Weapon.OTHER);hits.clear();bolts.clear();return false;
        }
        build.equip(gear.weapon(),gear.bookSlots());
        if(run.phase()!=COMBAT){
            hits.clear();bolts.clear();
            if(run.phase()==OPEN)settle(p,run);
            build.draft(ThreadLocalRandom.current());
        }
        kit.offer=build.token();return kit.offer==0;
    }
    void tick(ServerPlayer p,Journey run,Raid raid,boolean ready){
        if(kit.attack>0&&ready)kit.attack--;
        if(ready&&run.phase()==COMBAT){
            fly(p,run);
            while(!hits.isEmpty())proc(p,run,hits.removeFirst());
        }
        var state=ready?raid.combat.tick(p,run,kit):new Combat.State(null,CombatStats.EMPTY);
        var target=state.target();
        // Keep an already-ready teammate at the checkpoint while a draft is open.
        int hunt=ready?raid.pursuit(p,run,target):kit.offer!=0&&kit.hunt?0:-1;
        var frame=new VaultNet.Frame(run.id(),run.phase().ordinal(),0,0,0,kit.offer,
            target==null?0:target.m_19879_(),target==null?0:(int)ceil(target.m_21223_()),
            target==null?0:(int)ceil(target.m_21233_()),0,0,kit.kills,run.origin,0,0,0,0,0,
            state.stats(),Skill.Panel.EMPTY,0,0,hunt,0,0,VaultNet.Passives.EMPTY,run.seed(),run.node(),run.visited());
        boolean refresh=p.m_284548_().m_46467_()%60==0;
        if(!frame.equals(last)||refresh){VaultNet.sync(p,frame);last=frame;}
        if(panel==null||panel.offer()!=kit.offer||panel.xp()!=build.xp()||refresh||kit.offer==-1){
            var choices=kit.offer==-1?gear.choices(p):List.<Loadout.Choice>of();
            var next=new VaultNet.Water(run.origin,kit.offer,build.xp(),build.level(),build.premium(),choices,build.hand(),build.ranks());
            if(!next.equals(panel)||refresh){VaultNet.water(p,next);panel=next;}
        }
    }
    boolean launch(ServerPlayer p,Journey run,Mob target){
        if(build.weapon()!=Weapon.SPELL||run.phase()!=COMBAT||!valid(p,run,target)||bolts.size()>=4)return false;
        p.m_21011_(InteractionHand.MAIN_HAND,true);
        bolts.add(new Bolt(p,target));return true;
    }
    private static boolean valid(ServerPlayer p,Journey run,Mob m){
        return m.m_6084_()&&m.m_9236_()==p.m_284548_()&&p.m_20280_(m)<=18*18
            &&Encounter.tagged(m,run)&&Encounter.inCourt(run,p)&&p.m_142582_(m);
    }
    // The server advances a seeking spell at a bounded speed and checks line of sight again on impact.
    private void fly(ServerPlayer p,Journey run){
        for(var it=bolts.iterator();it.hasNext();){
            Bolt b=it.next();Mob m=b.target;
            if(++b.age>20||!valid(p,run,m)){it.remove();continue;}
            double dx=m.m_20185_()-b.x,dy=(m.m_20186_()+m.m_20188_())*.5-b.y,dz=m.m_20189_()-b.z;
            double len=sqrt(dx*dx+dy*dy+dz*dz),step=min(1,1.7/max(.001,len));
            for(int i=0;i<3;i++){
                b.x+=dx*step/3;b.y+=dy*step/3;b.z+=dz*step/3;
                p.m_284548_().m_8767_(ParticleTypes.f_175830_,b.x,b.y+.12*sin(b.age+i*2),b.z,2,.04,.04,.04,.01);
            }
            if(step<1)continue;
            it.remove();
            if(m.m_6469_(Elements.source(p,Skill.ARCANE),build.arcane()))echo(m,Weapon.SPELL);
        }
    }
    // Defer additional hits until the original LivingDamageEvent and armor calculation have returned.
    void echo(Mob m,Weapon type){
        if(type==build.weapon()&&hits.size()<16)hits.addLast(new Impact(m,type));
    }
    private void pulse(ServerPlayer p,Journey run,Mob m,Skill skill,float amount){
        if(amount<=0||!valid(p,run,m))return;
        p.m_284548_().m_8767_(skill==Skill.LIGHTNING?ParticleTypes.f_175830_:ParticleTypes.f_123745_,
                m.m_20185_(),m.m_20186_()+1,m.m_20189_(),6,.19,.16,.19,.03);
        m.m_6469_(Elements.source(p,skill),amount);
    }
    private void proc(ServerPlayer p,Journey run,Impact hit){
        Mob m=hit.mob;
        if(hit.weapon!=gear.weapon()||!Encounter.tagged(m,run))return;
        int count=++strikes;
        boolean blade=hit.weapon!=Weapon.SPELL&&hit.weapon!=Weapon.BOW;
        boolean storm=build.rank(STORM)>0,heavy=blade&&count%3==0;
        boolean spark=count%(storm?2:3)==0&&build.rank(SPARK)>0;
        if(spark)pulse(p,run,m,Skill.LIGHTNING,3*build.rank(SPARK));
        if(heavy)pulse(p,run,m,Skill.HOLY,6*build.rank(HEAVY));
        if(!blade&&count%2==0)pulse(p,run,m,Skill.ARCANE,4*build.rank(hit.weapon==Weapon.SPELL?DOUBLE:VOLLEY));
        int area=count%(build.rank(TIDE)>0?2:4)==0?4*build.rank(RING):0;
        if(heavy)area+=8*build.rank(BLADESTORM);
        if(spark&&storm)area+=3*build.rank(SPARK);
        int sweep=blade?3*build.rank(SWEEP):0;
        int extra=blade?0:build.rank(hit.weapon==Weapon.SPELL?BOUNCE:SPLIT);
        if(area+sweep+extra==0)return;
        Mob from=m;
        for(Mob other:Raid.guards(p,run.id(),18)){
            if(other==m)continue;
            if(other.m_20280_(m)<=16)pulse(p,run,other,Skill.LIGHTNING,area);
            if(other.m_20280_(p)<=16)pulse(p,run,other,Skill.HOLY,sweep);
            if(extra>0&&other.m_20280_(from)<=100&&from.m_142582_(other)){
                boolean mage=hit.weapon==Weapon.SPELL;
                pulse(p,run,other,Skill.ARCANE,(mage?build.arcane()*.6f:5f)*(1+build.rank(mage?NOVA:RAIN)));
                if(mage)from=other;
                extra--;
            }
        }
    }
}
