package io.embercrypt;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import static io.embercrypt.CombatTest.*;
import static io.embercrypt.Formation.*;

public class FormationTest {
    static void recipes(){
        var seen=new HashSet<EnumSet<Formation>>();
        int triples=0;
        for(Fusion fusion:Fusion.values()){
            var ingredients=EnumSet.copyOf(fusion.parts);
            int size=fusion.triple()?3:2;
            check(ingredients.size()==size&&fusion.parts.size()==size&&seen.add(ingredients),"unique ingredients "+fusion);
            check(!fusion.active(0)&&fusion.missing(0)==size,"empty journal");
            if(fusion.triple())triples++;
            for(Formation last:ingredients){
                int partial=0;
                for(Formation f:ingredients)if(f!=last)partial=f.raise(partial);
                int full=last.raise(partial);
                check(!fusion.active(partial)&&fusion.missing(partial)==1,"missing "+last);
                check(fusion.active(full)&&fusion.missing(full)==0&&Fusion.unlockedBy(last,partial).contains(fusion),"unlock "+fusion);
                check(Fusion.unlockedBy(last,full).isEmpty(),"upgrades do not unlock twice");
            }
        }
        check(triples==8&&seen.size()==24,"sixteen pairs, eight triples");
        for(Formation f:values()){
            var list=Fusion.forStar(f);
            check(EnumSet.copyOf(list).size()==7&&list.size()==7&&list.stream().allMatch(r->r.contains(f))
                &&list.stream().filter(Fusion::triple).count()==3,"recipe index "+f);
        }
    }
    static void legacy(){
        var data=new RaidTest.Data();
        // 0.9.0 saved a level-one lance and blade plus the pending third-floor draft.
        data.m_128405_("formations",0x50);
        data.m_128405_("formationRooms",(1<<1)|(1<<4)|(1<<7));
        data.m_128405_("offer",0x10007521);
        var k=new Kit(data);
        check(k.formations==LANCE.raise(SLASH.raise(0))&&room(k.offer)==7&&card(k.offer,1)==RAIN,"legacy ranks and offer");
        var unlocked=Fusion.unlockedBy(RAIN,k.formations);
        check(unlocked.size()==3&&unlocked.get(0).triple(),"two pairs and one priority fusion");
        check(k.pickFormation(1)==RAIN,"claim stored card");
        var restored=new Kit(data);
        check(restored.offer==0&&!restored.offerFormation(7,new Random(7))
                &&unlocked.stream().allMatch(f->f.active(restored.formations)),"legacy upgrade and no duplicate reward");
    }
    static void buildPath(){
        // Deliberately take the combination offer rather than buying rerolls.
        var rng=new Random(84);
        for(int i=0;i<64;i++){
            var data=new RaidTest.Data();var k=new Kit(data);
            for(int floor=0;floor<8;floor++){
                check(k.offerFormation(floor*3+1,rng),"path offer");
                int slot=floor==0?0:1;
                var chosen=card(k.offer,slot);
                var gained=Fusion.unlockedBy(chosen,k.formations);
                if(floor>0)check(!gained.isEmpty(),"extend existing build");
                if(floor>=2)check(gained.get(0).triple(),"complete a three-star recipe from floor three");
                check(k.pickFormation(slot)==chosen,"path choice");
                k=new Kit(data);
            }
            for(var recipe:Fusion.values())check(recipe.active(k.formations),"eight picks can complete "+recipe);
        }
    }
    static void ledger(){
        int mask=0;
        for(Formation f:values()){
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
                if(room==1)check(card(old,0)==LANCE||card(old,0)==DAWN||card(old,0)==SLASH,"automatic starter");
                boolean upgrade=false,canPair=false,canTriple=false;
                for(Formation f:values()){
                    if(f.rank(before)>0&&f.rank(before)<3)upgrade=true;
                    for(Fusion recipe:Fusion.unlockedBy(f,before)){
                        if(recipe.triple())canTriple=true;
                        else canPair=true;
                    }
                }
                if(upgrade){
                    check(card(old,0).rank(before)>0,"upgrade slot");
                    var combo=Fusion.unlockedBy(card(old,1),before);
                    if(canTriple)check(!combo.isEmpty()&&combo.get(0).triple(),"triple priority");
                    else if(canPair)check(!combo.isEmpty(),"pair priority");
                }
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
        w.time++;Raid.action(p,new VaultNet.Action(1,next));
        check(k.formations==card(next,1).raise(0)&&k.offer==0&&k.gold==12,"committed card cannot be replayed");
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
        k.formations=SLASH.raise(LANCE.raise(0));k.hunt=true;
        fx.tick(p,run,k,null);
        approx(a.damage,4);approx(b.damage,8);
        check(k.dash==0&&stars.pending()==1,"automatic blade and lance without a dash");
        w.time++;Raid.action(p,new VaultNet.Action(VaultNet.DASH,0));
        check(k.dash>0&&stars.pending()==1,"manual dash does not create stars");
        w.time=4;fx.tick(p,run,k,null);approx(a.damage,8);approx(b.damage,12);
        w.time=59;fx.tick(p,run,k,null);approx(a.damage,8);approx(b.damage,12);
        w.time=60;fx.tick(p,run,k,null);approx(a.damage,12);approx(b.damage,12);
        w.time=64;fx.tick(p,run,k,null);approx(a.damage,16);approx(b.damage,16);
        k.hunt=false;k.formations=STAR.raise(0);
        raid.skills.manual(p,run,k,raid.combat,Skill.SHOCK.ordinal());
        check(stars.pending()==1,"shock triggers comet");
        fx.launch(p,run,0,Skill.FIRE,1,20,0);fx.impact(p,run,0,Skill.FIRE,a,20);
        check(stars.pending()==1,"comet cooldown");
        w.time++;fx.tick(p,run,k,null);
        approx(a.damage,16+13+6);approx(b.damage,16);
        k.formations=WINGS.raise(DAWN.raise(0));
        for(int i=0;i<2;i++)fx.launch(p,run,0,Skill.FIRE,1,20,0);
        check(stars.pending()==2,"one ice volley during cooldown");
        float total=a.damage+b.damage;
        for(int i=0;i<5;i++){w.time++;fx.tick(p,run,k,null);}
        approx(a.damage+b.damage-total,5+4.5f+2.5f);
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
        before=b.damage;
        w.time+=2;fx.tick(p,run,k,null);approx(b.damage-before,4);
        check(wrong.damage==0&&hidden.damage==0&&far.damage==0,"room, sight and range");
        w.time+=10;stars.kill(p,run,k,a);
        check(stars.pending()==1,"queued magic arrow");
        w.time+=3;stars.tick(p,new Journey(1,Journey.Phase.COMBAT),k,null);
        check(stars.pending()==0&&wrong.damage==0,"no cross-room carryover");
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();recipes();legacy();buildPath();ledger();server();combat();
        System.out.println("Pass (no Iron classes): 256 eight-floor draft simulations, 64 fusion paths, 16 pairs and eight triples, legacy saves, upgrades, rerolls, stale actions, automatic blades independent of dash, all eight formation triggers and room isolation.");
    }
}
