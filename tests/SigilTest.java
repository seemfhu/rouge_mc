package io.embercrypt;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import static io.embercrypt.CombatTest.*;
import static io.embercrypt.Sigil.*;

public class SigilTest {
    static int bits(Sigil... seals){int v=0;for(var s:seals)v|=1<<s.ordinal();return v;}
    static void effects(){
        var w=new Field();w.id=RuntimeTest.vault.id;
        var p=new User();p.place=w;p.x=p.z=.5;p.y=97;
        var raid=Raid.of(p);var k=raid.kit;var run=EmberCrypt.session(w);
        run.tick(new VaultWorld(w),true,false);
        var near=w.foe(1,2,0,true);var far=w.foe(2,9,0,true);var wrong=w.foe(3,2,1,true);
        var fx=raid.skills.effects;
        k.sigils=bits(PRISM,ARC,MIRROR);
        fx.launch(p,run,0,Skill.SHOCK,1,20,4);
        fx.impact(p,run,0,Skill.SHOCK,near,20);
        check(fx.pending()==3,"prism, chain, mirror");
        w.time=1;fx.tick(p,run,k,null);approx(far.damage,15);
        w.time=3;fx.tick(p,run,k,null);approx(far.damage,27);
        w.time=12;fx.tick(p,run,k,null);approx(near.damage,9);
        k.sigils=bits(STAR);
        fx.impact(p,run,0,Skill.ICE,near,20);fx.impact(p,run,0,Skill.ICE,near,20);
        check(fx.pending()==1,"star two matching hits");
        far.x=6.5;
        w.time=24;fx.tick(p,run,k,null);approx(near.damage,21);approx(far.damage,39);
        k.sigils=bits(GALE,MINT);k.gold=130;
        check(k.dashTime()==29&&k.rankBonus()==3,"wind and crown");
        k.gold=29;check(k.rankBonus()==0,"spending lowers crown");
        fx.step(p,run,7);w.time+=4;fx.tick(p,run,k,null);approx(near.damage,28);
        k.sigils=bits(HUNTER,ASH);
        var hit=DamageRules.Hit.roll(CombatStats.of(k,Weapon.SWORD,6,2,0,false),k,run,99);
        for(int i=1;i<=3;i++){
            DamageRules.strike(p,near,hit);
            check(fx.pending()==(i==3?1:0),"third strike");
        }
        float before=near.damage;w.time++;fx.tick(p,run,k,null);approx(near.damage,before+8);
        fx.burst(p,run,near,9,Skill.FIRE);w.time++;fx.tick(p,run,k,null);approx(near.damage,before+17);
        check(wrong.damage==0,"all sigil effects respect guards");
        k.magic=10;approx(HUNTER.power(k),14);approx(GALE.power(k),16);
    }
    static void storm(){
        var w=new Field();w.id=RuntimeTest.vault.id;
        var p=new User();p.place=w;p.x=p.z=.5;p.y=97;
        var raid=Raid.of(p);var k=raid.kit;var run=EmberCrypt.session(w);
        run.tick(new VaultWorld(w),true,false);
        var a=w.foe(11,2,0,true);var b=w.foe(12,4,0,true);var far=w.foe(13,6,0,true);
        var wrong=w.foe(14,2,1,true);var fx=raid.skills.effects;
        k.skill=Skill.FIRE;k.reserve=Skill.ICE;
        k.relics=Relics.THUNDER.bit();
        fx.impact(p,run,0,Skill.ICE,a,1);
        fx.impact(p,run,0,Skill.HEAL,a,5);
        fx.impact(p,run,0,Skill.FIRE,wrong,5);
        check(fx.pending()==1,"only the valid reserve hit procs thunder");
        w.time++;fx.tick(p,run,k,null);
        approx(a.damage,4);approx(b.damage,4);
        k.relics|=Relics.CORE.bit();
        fx.impact(p,run,0,Skill.FIRE,a,1);
        fx.weaponHit(p,run,k,a);
        w.time++;fx.tick(p,run,k,null);
        approx(a.damage,10);approx(b.damage,10);
        k.relics|=Relics.FOCUS.bit();
        fx.weaponHit(p,run,k,a);
        w.time++;fx.tick(p,run,k,null);
        approx(a.damage,18);approx(b.damage,18);approx(far.damage,0);approx(wrong.damage,0);
        check(k.shockPower()==13&&k.radius()==4&&k.shockTime()==100,"no shock dependency");
        fx.weaponHit(p,run,k,a);
        fx.tick(p,new Journey(0,Journey.Phase.OPEN),k,null);
        fx.weaponHit(p,run,k,a);
        check(fx.pending()==0,"no strike or proc carried to the next fight");
    }
    static void matchedOffers(){
        for(int seed=0;seed<256;seed++){
            var rng=new Random(seed);var k=new Kit(null);
            k.major=Spec.HAIL;k.relics=Relics.CORE.bit()|Relics.HEART.bit();
            k.canStrike=false;
            int hand=Relics.draw(k,0,rng);
            check(Relics.choice(hand,0)==Relics.THUNDER,"finish matching set first for a spell build");
            for(int slot=0;slot<3;slot++)
                check(Relics.choice(hand,slot).usable(k),"staff cards are usable");
            k.relics=Relics.THUNDER.bit();
            var upgrade=Relics.choice(Relics.draw(k,0,rng),0);
            check(upgrade==Relics.FOCUS||upgrade==Relics.CORE,"staff can finish the storm set");
            k.relics=0;k.runes=Rune.SPLIT.raise(0);
            int seal=Sigil.draw(5,k,false,rng);
            check(card(seal,0)==PRISM,"offer prism for an existing split");
            for(int i=0;i<3;i++)check(card(seal,i)!=HUNTER,"avoid unusable hunter");
            k.sigils=bits(MIRROR);
            var rune=Rune.draw(9,k,0,rng);
            check(Rune.card(rune,0)==Rune.ECHO,"pair echo and mirror");
            check(Rune.card(rune,1)==Rune.MASTERY||Rune.card(rune,1)==Rune.SIPHON,"utility option");
        }
    }
    static class Compact extends FieldGuideTest.Small {
        public int m_280488_(net.minecraft.client.gui.Font font,String text,int x,int y,int color){
            if(y>=28&&y<103){
                int width=text.chars().map(c->c==' '?4:c<128?6:9).sum();
                int left=14+72*((x-14)/72);
                check(x>=left&&x+width<=left+68,"label crosses card edge "+text);
            }
            return super.m_280488_(font,text,x,y,color);
        }
    }
    static void rewardPreview(java.lang.reflect.Field state)throws Exception{
        var hud=new Compact();
        var k=new Kit(null);
        var rng=new Random(93);
        k.relics=Relics.CORE.bit();k.major=Spec.HAIL;
        for(int n=0;n<48;n++){
            k.runes=Rune.SPLIT.raise(0);k.sigils=bits(MIRROR);
            int seal=Sigil.draw(5,k,false,rng),rune=Rune.draw(6,k,0,rng);
            int relic=Relics.draw(k,0,rng);
            for(int hand:new int[]{seal,rune,relic}){
                state.set(null,new VaultNet.Frame(5,2,128,3,k.relics,hand,0,0,0,0,0,0,0,0,0,0,0,0,
                        CombatStats.EMPTY,Skill.Panel.EMPTY,k.runes,0,0,k.sigils));
                for(int i=0;i<3;i++){
                    PickerTest.click(80+120*i,100);hud.draw();
                    if(hand==relic&&i==0)
                        check(hud.has("成套")&&hud.has("风暴之眼")&&hud.has(RelicSet.STORM.pair),"set preview");
                    if(hand!=relic)check(hud.has("契合"),"matched mechanics are visible");
                }
            }
        }
    }
    static void ledger()throws Exception{
        var state=new RaidTest.Data();var kit=new Kit(state);
        kit.skill=Skill.BLOOD;kit.reserve=Skill.LIGHTNING;kit.sigilRooms=1<<17;
        kit.sigils=bits(GALE,HUNTER)|SCAR;kit.save();
        var k=new Kit(state);
        check(k.skill==Skill.BLOOD&&k.reserve==Skill.LIGHTNING&&k.sigils==kit.sigils&&k.sigilRooms==kit.sigilRooms,"save");
        var s=new Skill.Panel(Skill.BLOOD,Skill.ALL,5,140,15,2,true,false,Skill.Status.READY,Skill.LIGHTNING);
        var f=new VaultNet.Frame(21,2,40,4,3,0,0,0,0,0,0,19,0,0,0,0,2,1,CombatStats.EMPTY,s,0,0,-1,k.sigils);
        var buf=new FriendlyByteBuf(){
            final ArrayDeque<Integer> values=new ArrayDeque<>();
            public FriendlyByteBuf m_130130_(int n){values.add(n);return this;}
            public int m_130242_(){return values.remove();}
        };
        f.encode(buf);check(f.equals(VaultNet.Frame.read(buf))&&buf.values.isEmpty(),"packet");
        var field=VaultNet.class.getDeclaredField("latest");field.setAccessible(true);field.set(null,f);
        var mc=Minecraft.m_91087_();mc.f_91073_=new AimTest.Ground();mc.f_91074_=new ClientTest.Hero();
        var hud=new AimTest.Hud();PickerTest.press(73);PickerTest.press(51);hud.draw();
        check(hud.has("已刻印")&&hud.has("2 / 8")&&hud.has("上限减 1 心"),"third tab");
        PickerTest.press(73);
        int draft=Sigil.draw(16,k.sigils,true,new Random(301));
        field.set(null,TierTest.frame(16,Journey.Phase.OPEN,-1,draft));hud.draw();
        check(hud.has("选择契印")&&hud.has("血祭坛")&&!hud.has("进入下一间"),"blood contract");
        for(int i=0;i<3;i++)check(hud.has(Sigil.card(draft,i).title),"each option visible");
        check(Skill.at(0,1)==Skill.SHOCK&&Skill.at(7,Skill.ALL)==Skill.SHOCK,"palette order");
        rewardPreview(field);
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();effects();storm();matchedOffers();ledger();
        System.out.println("Pass (test doubles): eight sigils, both active slots and weapon lightning, 256 loadout-aware drafts, late-room ledger, paired spell packet, third tab and altar UI.");
    }
}
