package io.embercrypt;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import static io.embercrypt.Blessings.Card.*;
import static io.embercrypt.Journey.Phase.*;

/** Per-player controller for the water campaign. No client action can set a hit or grant a rank. */
final class Dive {
    final Loadout gear=Loadout.spells();
    private final Kit kit;
    private final Blessings build;
    private final CompoundTag data;
    private VaultNet.Water panel;
    private VaultNet.Frame last;
    final Awakening style;
    private void equipped(){
        build.equip(gear.weapon(),gear.bookSlots());
        build.focus(gear.spellPower(),gear.affinity());
    }
    Dive(ServerPlayer p,Kit kit,CompoundTag data,int origin){
        this.kit=kit;this.data=data;build=kit.blessings;
        style=new Awakening(build);kit.kills=Math.max(0,data.m_128451_("defeats"));build.bind(data);gear.bind(p,origin);build.activate(gear.weapon());
        kit.hunt=data.m_128451_("manual")==0;
        kit.offer=-1;
    }
    boolean admit(ServerPlayer p,Loadout draft,int id){
        if(!gear.accept(p,draft,id))return false;
        equipped();kit.offer=build.token();panel=null;
        return true;
    }
    void action(ServerPlayer p,VaultNet.Action msg){
        var run=EmberCrypt.current(p.m_284548_());
        if(run!=null&&run.endless()>0&&msg.key()!=VaultNet.HUNT)return;
        if(msg.key()==VaultNet.EQUIP){
            if(kit.offer==-1&&gear.choose(p,msg.argument())){
                equipped();
                kit.offer=build.token();panel=null;
            }
        }else if(msg.key()==VaultNet.HUNT){
            if(kit.offer==0&&(msg.argument()==0||msg.argument()==1)){
                kit.hunt=msg.argument()==1;data.m_128405_("manual",kit.hunt?0:1);
            }
        }else if(msg.key()==VaultNet.REROLL){
            if(kit.offer>0&&msg.argument()==kit.offer&&build.refresh(kit.offer,ThreadLocalRandom.current())){
                kit.offer=build.token();panel=null;
            }
        }else if(kit.offer>0&&msg.argument()==kit.offer&&build.choose(kit.offer,msg.key())){
            kit.offer=0;panel=null;
        }
    }
    void kill(ServerPlayer p,Journey run,Mob defeated,Bestiary foe){
        kit.kills++;data.m_128405_("defeats",kit.kills);
        // Existing on-kill recovery still works. No XP, currency or draft debt.
        if(build.rank(MEND)>0)p.m_5634_(build.rank(MEND));
        if(run.endless()>0)return;
        int coins=build.kill(foe);
        VaultNet.harvest(p,new VaultNet.HarvestCue(defeated.m_20185_(),defeated.m_20186_(),defeated.m_20189_(),
            run.origin,run.seed(),run.id()/3,coins,1));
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
            int before=build.xp();
            if(build.clear(floor,n,elite||n==Moon.BOSS)){
                if(n==Moon.BOSS&&Moon.gates(run.visited())==1)build.singleGateBonus();
                if(build.xp()>before)VaultNet.harvest(p,new VaultNet.HarvestCue(p.m_20185_(),p.m_20186_(),p.m_20189_(),
                    run.origin,run.seed(),floor,0,build.xp()-before));
                p.m_5634_(n==Moon.BOSS?6:2);
            }
        }
    }
    boolean prepare(ServerPlayer p,Journey run){
        if(run.phase()==COMPLETE){
            kit.offer=0;style.reset();return true;
        }
        boolean ready=gear.maintain(p);
        if(!ready){
            if(run.inEndless()){
                Endless.withdraw(p,run);
                kit.offer=0;style.reset();return false;
            }
            kit.offer=-1;build.activate(Weapon.OTHER);style.reset();return false;
        }
        equipped();
        if(run.inEndless()){
            if(run.phase()!=COMBAT)style.reset();
            kit.offer=0;
            return true;
        }
        if(run.phase()!=COMBAT){
            style.reset();
            if(run.phase()==OPEN)settle(p,run);
            build.draft(ThreadLocalRandom.current());
        }
        kit.offer=build.token();return kit.offer==0;
    }
    void tick(ServerPlayer p,Journey run,Raid raid,boolean ready){
        if(kit.attack>0&&ready)kit.attack--;
        if(ready&&run.phase()==COMBAT){
            style.tick(p,run);
        }
        var state=ready?raid.combat.tick(p,run,kit):new Combat.State(null,CombatStats.EMPTY);
        var target=state.target();
        // Keep an already-ready teammate at the checkpoint while a draft is open.
        int hunt=ready?raid.pursuit(p,run,target):kit.offer!=0&&kit.hunt?0:-1;
        var frame=new VaultNet.Frame(run.id(),run.phase().ordinal(),build.coins(),run.endless(),0,kit.offer,
            target==null?0:target.m_19879_(),target==null?0:Endless.display(run,target,target.m_21223_()),
            target==null?0:Endless.display(run,target,target.m_21233_()),0,0,kit.kills,run.origin,0,0,0,0,0,
            state.stats(),Skill.Panel.EMPTY,0,0,hunt,0,0,VaultNet.Passives.EMPTY,run.seed(),run.node(),run.visited());
        boolean refresh=p.m_284548_().m_46467_()%60==0;
        if(!frame.equals(last)||refresh){VaultNet.sync(p,frame);last=frame;}
        if(panel==null||panel.offer()!=kit.offer||panel.xp()!=build.xp()||refresh||kit.offer==-1){
            var choices=kit.offer==-1?gear.choices(p):List.<Loadout.Choice>of();
            var next=new VaultNet.Water(run.origin,kit.offer,build.xp(),build.level(),build.premium(),choices,build.hand(),build.ranks(),build.refreshPrice());
            if(!next.equals(panel)||refresh){VaultNet.water(p,next);panel=next;}
        }
    }
    void echo(Mob m,Weapon type){style.echo(m,type);}
}
