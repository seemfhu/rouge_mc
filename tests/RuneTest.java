package io.embercrypt;

import java.util.*;
import static io.embercrypt.CombatTest.*;
import static io.embercrypt.Rune.*;

public class RuneTest {
    private static void offers(){
        var rng=new Random(611);
        for(int t=0;t<500;t++){
            var store=new RaidTest.Data();
            var kit=new Kit(store);
            check(!kit.offerRune(0,Branch.HALL,rng),"style first");
            kit.style=Doctrine.BLOOD;
            for(int room:new int[]{0,3,6,7,9,12}){
                Branch role=room==7?Branch.STORM:Branch.HALL;
                check(kit.offerRune(room,role,rng),"draft in hall or shrine");
                kit=new Kit(store);
                int old=kit.offer;
                check(draft(old)&&!refreshed(old)&&card(old,0).ordinal()<4,"opening offer");
                check(kit.pickRune(3)==null&&kit.pickRune(-1)==null&&kit.pick(0)==null,"invalid actions");
                var previous=EnumSet.noneOf(Rune.class);
                for(int i=0;i<3;i++)check(previous.add(card(old,i))&&card(old,i).rank(kit.runes)<3,"unique");
                kit.gold=7;check(!kit.reroll(rng)&&kit.offer==old,"insufficient coins");
                kit.gold=20;check(kit.reroll(rng),"paid reroll");kit=new Kit(store);
                check(refreshed(kit.offer)&&!kit.reroll(rng)&&kit.gold==12,"once only");
                var seen=EnumSet.noneOf(Rune.class);
                for(int i=0;i<3;i++){
                    Rune option=card(kit.offer,i);
                    check(seen.add(option)&&option.rank(kit.runes)<3,"no max or duplicates");
                    if(room==0)check(!previous.contains(option),"fresh choices");
                }
                int ranks=kit.runes;
                Rune choice=kit.pickRune(rng.nextInt(3));kit=new Kit(store);
                check(choice.rank(kit.runes)==choice.rank(ranks)+1&&kit.offer==0,"save choice");
                check(!kit.offerRune(room,role,rng)&&kit.pickRune(0)==null,"no farming");
            }
            check(!kit.offerRune(4,Branch.CAMP,rng)&&!kit.offerRune(8,Branch.BOSS,rng),"other rooms");
        }
        check(MASTERY.raise(0xfff)==0xfff&&Rune.draw(3,0xfff,0,rng)==0,"cap");
    }
    private static void combat(){
        var world=new Field();world.id=RuntimeTest.vault.id;
        var p=new User();p.place=world;p.x=.5;p.y=97;p.z=.5;
        var raid=Raid.of(p);var run=EmberCrypt.session(world);
        run.tick(new VaultWorld(world),true,false);
        var near=world.foe(1,2,0,true);var second=world.foe(2,3,0,true);
        var distant=world.foe(3,6,0,true);var end=world.foe(4,11,0,true);
        var wrong=world.foe(5,1,1,true);var wall=world.foe(6,5,0,false);
        var k=raid.kit;var book=raid.skills;var fx=book.effects;
        for(Rune r:values())k.runes=r.raise(k.runes);
        k.runes=CHAIN.raise(CHAIN.raise(k.runes));
        k.runes=ECHO.raise(k.runes);
        check(k.shockPower()==18,"mastery");
        book.manual(p,run,k,raid.combat,0);
        approx(near.damage,18);approx(second.damage,18);approx(distant.damage,0);
        check(p.hp==11&&fx.pending()==6&&fx.meter(0)==118,"one credit per cast");
        for(world.time=1;world.time<=25;world.time++)book.tick(p,run,k,raid.combat);
        approx(near.damage,18+2*8.1f);approx(second.damage,18+10.8f+2*8.1f);
        approx(distant.damage,9.9f+10.8f);approx(end.damage,10.8f);
        check(wrong.damage==0&&wall.damage==0&&fx.pending()==0&&p.hp==11,"no side effects");
        k.runes=RESONANCE.raise(0);
        world.time=100;k.shock=0;book.manual(p,run,k,raid.combat,0);
        check(fx.meter(100)==128&&fx.meter(259)==121&&fx.meter(260)==0,"rolling 8s meter");
        world.time=200;k.shock=0;book.manual(p,run,k,raid.combat,0);
        float before=near.damage;
        check(fx.meter(200)==0&&fx.pending()==1,"three shocks trigger");
        world.time+=12;book.tick(p,run,k,raid.combat);
        approx(near.damage,before+7.8f);approx(distant.damage,20.7f+7.8f);
        fx.impact(p,run,k.runes,Skill.FIRE,near,10);
        fx.impact(p,run,k.runes,Skill.ICE,wrong,10);
        fx.impact(p,run,k.runes,Skill.HEAL,near,10);
        check(fx.meter(world.time)==218,"unrelated hits ignored");
        world.time+=161;fx.impact(p,run,k.runes,Skill.ICE,near,10);
        check(fx.meter(world.time)==318,"expired streak resets");
        fx.impact(p,run,k.runes,Skill.FIRE,near,10);
        check(fx.meter(world.time)==0&&fx.pending()==1,"mixed pair");
        fx.tick(p,new Journey(1,Journey.Phase.COMBAT),k,null);
        check(fx.pending()==0,"room change");
        fx.launch(p,run,ECHO.raise(0),Skill.SHOCK,1,5,4);
        fx.tick(p,new Journey(0,Journey.Phase.OPEN),k,null);
        check(fx.pending()==0,"clear cancels effects");
        fx.launch(p,run,SPLIT.raise(0),Skill.SHOCK,1,10,4);
        distant.visible=false;world.time++;fx.tick(p,run,k,null);
        approx(distant.damage,28.5f);
    }
    private static void balance(){
        var s=new FusionTest.ArenaSpy();
        var k=s.kit;
        k.sigils=1<<Sigil.STAR.ordinal();
        k.runes=RESONANCE.raise(SIPHON.raise(0));
        s.effects.impact(s.player,s.run,k.runes,Skill.FIRE,s.a,10);
        s.field.time=8;s.effects.impact(s.player,s.run,k.runes,Skill.ICE,s.a,10);
        approx(s.player.hp,11); // Alternating spells cannot bypass the drain interval.
        s.tick(20);
        approx(s.a.damage,9); // 60% from the seal plus the first 30% upgrade.
        s.effects.impact(s.player,s.run,k.runes,Skill.ICE,s.a,10);
        approx(s.player.hp,12);
        for(int rank:new int[]{6,7,14}){
            s=new FusionTest.ArenaSpy();
            k=s.kit;k.path=Discipline.FIRE;k.skill=Skill.FIRE;k.learned=Skill.FIRE.bit();
            k.relics=Relics.THUNDER.bit();k.magic=rank;
            check(s.effects.stars.cast(s.player,s.run,k,Skill.FIRE,s.a),"cast upgraded fire");
            s.field.time=1;s.effects.tick(s.player,s.run,k,null);
            float power=8*(1.48f+(rank-6)*.04f);
            approx(s.a.damage,power);
            s.field.time=2;s.effects.tick(s.player,s.run,k,null);
            approx(s.a.damage,power+4);
            check(s.effects.pending()==0,"one thunder hit for a fallback primary");
        }
    }
    private static void hud()throws Exception{
        var state=VaultNet.class.getDeclaredField("latest");state.setAccessible(true);
        var mc=net.minecraft.client.Minecraft.m_91087_();
        mc.f_91073_=new AimTest.Ground();mc.f_91074_=new ClientTest.Hero();
        var hud=new AimTest.Hud();
        Random rng=new Random(40);
        int offer=Rune.draw(3,0,0,rng);
        for(int i=0;i<2;i++){
            state.set(null,TierTest.frame(3,Journey.Phase.OPEN,0,offer));hud.draw();
            check(hud.has("技能强化")&&!hud.has("进入下一间")&&hud.has(i==0?"重抽 8":"已重抽"),"draft overlay");
            for(int j=0;j<3;j++)check(hud.has(card(offer,j).title)&&hud.has(card(offer,j).benefit(1)),"card text");
            offer=Rune.draw(3,0,offer,rng);
        }
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();offers();combat();balance();hud();
        System.out.println("Pass (no Iron classes): 500 runs, 3000 drafts, persistence, capped ranks, reroll, upgrade HUD, split, chain, echoes, siphon, resonance and room cleanup.");
    }
}
