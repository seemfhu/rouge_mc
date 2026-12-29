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
        float before=near.damage;w.time++;fx.tick(p,run,k,null);approx(near.damage,before+7.8f);
        fx.burst(p,run,near,9,Skill.FIRE);w.time++;fx.tick(p,run,k,null);approx(near.damage,before+16.8f);
        check(wrong.damage==0,"all sigil effects respect guards");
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
        var hud=new AimTest.Hud();PickerTest.press(73);PickerTest.press(52);hud.draw();
        check(hud.has("已刻印")&&hud.has("2 / 8")&&hud.has("上限减 1 心"),"fourth tab");
        PickerTest.press(73);
        int draft=Sigil.draw(16,k.sigils,true,new Random(301));
        field.set(null,TierTest.frame(16,Journey.Phase.OPEN,-1,draft));hud.draw();
        check(hud.has("选择契印")&&hud.has("血祭坛")&&!hud.has("进入下一间"),"blood contract");
        for(int i=0;i<3;i++)check(hud.has(Sigil.card(draft,i).title),"each option visible");
        check(Skill.at(0,1)==Skill.SHOCK&&Skill.at(7,Skill.ALL)==Skill.SHOCK,"palette order");
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();effects();ledger();
        System.out.println("Pass (test doubles): eight sigil mechanics, mixed skill and rune charges, late-room ledger, paired spell packet, fourth tab and altar UI.");
    }
}
