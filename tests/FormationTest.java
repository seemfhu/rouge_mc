package io.embercrypt;

import java.util.EnumSet;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import static io.embercrypt.CombatTest.*;
import static io.embercrypt.Formation.*;

public class FormationTest {
    static void ledger(){
        int mask=0;
        for(Formation f:values()){
            check(f.partner()!=f&&f.partner().partner()==f&&f.linked(f.partner().raise(f.raise(0))),"pair "+f);
            for(int n=1;n<=3;n++){mask=f.raise(mask);check(f.rank(mask)==n,"upgrade "+f);}
            check(f.raise(mask)==mask,"max rank");
        }
        check(mask==MASK&&draw(1,mask,0,new Random(5))==0,"no capped offers");
        var rng=new Random(23);
        for(int seed=0;seed<256;seed++){
            var data=new RaidTest.Data();
            var k=new Kit(data);k.gold=64;
            for(int room=0;room<Arena.COUNT;room++){
                check(k.offerFormation(room,rng)==(room%3==1),"second rooms only");
                if(room%3!=1)continue;
                int old=k.offer,before=k.formations,coins=k.gold;
                check(draft(old)&&!Sigil.draft(old)&&!Rune.draft(old)&&!refreshed(old)&&room(old)==room,"draft isolation");
                if(room==1)check(card(old,0)==LANCE||card(old,0)==DAWN,"automatic starter");
                if(room==4)check(card(old,0).rank(before)==1&&card(old,1)==card(old,0).partner(),"upgrade or pair");
                var seen=EnumSet.noneOf(Formation.class);
                for(int pass=0;pass<2;pass++){
                    if(pass==1)check(k.reroll(rng),"first reroll");
                    for(int i=0;i<3;i++){
                        var f=card(k.offer,i);
                        check(f.rank(before)<3&&seen.add(f),"distinct eligible choices");
                    }
                }
                k=new Kit(data);
                check(refreshed(k.offer)&&room(k.offer)==room&&!k.reroll(rng)&&k.gold==coins-8,"saved reroll");
                check(k.pickFormation(-1)==null&&k.pickFormation(3)==null,"invalid slot");
                int slot=rng.nextInt(3);var chosen=card(k.offer,slot);
                check(k.pickFormation(slot)==chosen&&k.pickFormation(slot)==null,"commit once");
                k=new Kit(data);
                check(k.formations==chosen.raise(before)&&k.offer==0&&!k.offerFormation(room,rng),"no replay");
            }
            check(Integer.bitCount(k.formationRooms)==8&&k.gold==0,"eight decisions");
        }
    }
    static void server(){
        var w=new Field();w.id=RuntimeTest.vault.id;
        var p=new User();p.place=w;
        var raid=Raid.of(p);var k=raid.kit;k.style=Doctrine.MIGHT;
        var room=new Journey(4,Journey.Phase.OPEN,0,1);
        check(!raid.update(p,room,true)&&k.offer==VaultNet.SHOP,"branch service first");
        Raid.action(p,new VaultNet.Action(3,k.offer));
        check(!raid.update(p,room,true)&&draft(k.offer),"formation before departure");
        int offer=k.offer;k.gold=7;
        w.time++;Raid.action(p,new VaultNet.Action(VaultNet.REROLL,offer));
        check(k.gold==7&&k.offer==offer,"insufficient gold");
        k.gold=20;w.time++;Raid.action(p,new VaultNet.Action(VaultNet.REROLL,offer));
        int next=k.offer;
        check(refreshed(next)&&k.gold==12,"single debit");
        w.time++;Raid.action(p,new VaultNet.Action(0,offer));
        w.time++;Raid.action(p,new VaultNet.Action(99,next));
        check(k.offer==next&&k.formations==0,"stale and invalid action");
        w.time++;Raid.action(p,new VaultNet.Action(1,next));
        check(k.formations==card(next,1).raise(0)&&raid.update(p,room,true),"server pick unlocks exit");
    }
    static void combat(){
        var w=new Field(){
            public BlockState m_8055_(BlockPos pos){
                return new BlockState(){public boolean m_60795_(){return pos.m_123342_()>Arena.height(0);}};
            }
        };
        w.id=RuntimeTest.vault.id;
        var p=new User();p.place=w;p.x=p.z=.5;p.y=97;
        var raid=Raid.of(p);var k=raid.kit;var run=EmberCrypt.session(w);
        run.tick(new VaultWorld(w),true,false);
        var a=new RapidTest.Guard(1,w,2);var b=new RapidTest.Guard(2,w,5.5);
        var wrong=w.foe(3,1,1,true);var hidden=w.foe(4,1,0,false);var far=w.foe(5,16,0,true);
        var fx=raid.skills.effects;var stars=fx.stars;
        k.formations=WINGS.raise(STAR.raise(0));
        raid.skills.manual(p,run,k,raid.combat,Skill.SHOCK.ordinal());
        check(stars.pending()==3,"shock triggers wings and comet");
        fx.launch(p,run,0,Skill.FIRE,1,20,0);fx.impact(p,run,0,Skill.FIRE,a,20);
        check(stars.pending()==3,"internal cooldowns");
        for(int i=0;i<2;i++){w.time++;fx.tick(p,run,k,null);}
        approx(a.damage,13+5+6);approx(b.damage,0);
        k.formations=RAIN.raise(STAR.raise(NEEDLE.raise(HUNT.raise(0))));
        var hit=DamageRules.Hit.roll(CombatStats.of(k,Weapon.SWORD,6,2,0,false),k,run,99);
        for(int i=0;i<3;i++)DamageRules.strike(p,a,hit);
        check(stars.pending()==7,"three arrows, comet, two needles and skull");
        float before=a.damage;
        for(int i=0;i<5;i++){w.time++;fx.tick(p,run,k,null);}
        approx(a.damage-before,3*1.6f+6+5+5);
        Raid.death(new LivingDeathEvent(){
            public Marked getEntity(){return a;}
            public DamageSource getSource(){return Elements.source(p,Skill.SHOCK);}
        });
        check(stars.pending()==1&&k.kills==1,"kill volley");
        w.time+=2;fx.tick(p,run,k,null);approx(b.damage,4);
        k.formations=SLASH.raise(LANCE.raise(WINGS.raise(DAWN.raise(0))));
        before=a.damage;
        Raid.action(p,new VaultNet.Action(VaultNet.DASH,0));
        check(k.dash>0&&stars.pending()==2,"dash blade and chain");
        for(int i=0;i<5;i++){fx.tick(p,run,k,null);w.time++;}
        approx(a.damage-before,4+4+4.5f+2.5f);approx(b.damage,4+8+4);
        check(wrong.damage==0&&hidden.damage==0&&far.damage==0,"room, sight and range");
        k.formations=SLASH.raise(0);stars.dash(p,run,k);
        check(stars.pending()==1,"queued blade");
        w.time+=3;stars.tick(p,new Journey(1,Journey.Phase.COMBAT),k,null);
        check(stars.pending()==0&&wrong.damage==0,"no cross-room carryover");
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();ledger();server();combat();
        System.out.println("Pass (no Iron classes): 256 eight-floor draft simulations, save/reload, upgrades, rerolls, stale packets, all eight formation triggers, four pair effects and room isolation.");
    }
}
