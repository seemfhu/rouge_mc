package io.embercrypt;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.inventory.AbstractContainerMenu;
import static io.embercrypt.CombatTest.*;

public class SkillTest {
    public static void main(String[] args)throws Exception{
        try{Class.forName("io.redspace.ironsspellbooks.api.magic.MagicData");throw new AssertionError("Iron leaked into core tests");}
        catch(ClassNotFoundException expected){}
        RuntimeTest.main(args);new EmberCrypt();
        check(VaultKeys.CAMERA==86&&VaultKeys.DASH==342&&VaultKeys.REROLL==82,"legacy shortcuts");
        var world=new CombatTest.Field();world.id=RuntimeTest.vault.id;
        var p=new User();p.place=world;p.x=.5;p.y=97;p.z=.5;
        var raid=Raid.of(p);var run=EmberCrypt.session(world);
        run.tick(new VaultWorld(world),true,false);
        var foe=world.foe(1,3,0,true);
        var k=raid.kit;var book=raid.skills;
        var sheet=book.tick(p,run,k,raid.combat);
        check(sheet.skill()==Skill.SHOCK&&!sheet.automatic()&&!sheet.expanded(),"independent play");
        Raid.action(p,new VaultNet.Action(VaultNet.CYCLE,0));
        check(k.skill==Skill.SHOCK,"no unavailable skill");
        world.time++;
        Raid.action(p,new VaultNet.Action(VaultNet.AUTO,1));check(!k.automatic,"stale key");
        world.time++;
        Raid.action(p,new VaultNet.Action(VaultNet.AUTO,0));check(k.automatic,"auto setting");
        p.f_36096_=new AbstractContainerMenu();book.tick(p,run,k,raid.combat);
        p.f_36096_=null;k.offer=VaultNet.STYLE;world.time+=5;
        book.tick(p,run,k,raid.combat);check(foe.damage==0,"no shock in menu or draft");
        k.offer=0;world.time+=5;
        sheet=book.tick(p,run,k,raid.combat);
        check(foe.damage==13&&sheet.cooldown()==100,"auto shock");
        book.manual(p,run,k,raid.combat,0);check(foe.damage==13,"cooldown");
        k.shock=0;k.skill=Skill.ICE;world.time+=10;
        sheet=book.tick(p,run,k,raid.combat);
        check(!k.automatic&&sheet.skill()==Skill.SHOCK&&foe.damage==13,"missing dependency fallback stays manual");
        var data=new RaidTest.Data();var saved=new Kit(data);saved.skill=Skill.ARCANE;saved.automatic=true;saved.save();
        var restored=new Kit(data);check(restored.skill==Skill.ARCANE&&restored.automatic,"save");
        data.m_128405_("skill",-64);
        check(new Kit(data).skill==Skill.SHOCK&&!new Kit(data).automatic,"unknown id");
        var panel=new Skill.Panel(Skill.FIRE,31,4,101,16,12,true,false);
        var frame=new VaultNet.Frame(6,1,3,4,11,0,44,15,20,0,0,0,-512,5,8,1,2,1,CombatStats.EMPTY,panel,Rune.RESONANCE.raise(0),218);
        var b=new FriendlyByteBuf(){
            final ArrayDeque<Integer> q=new ArrayDeque<>();
            public FriendlyByteBuf m_130130_(int v){q.add(v);return this;}
            public int m_130242_(){return q.remove();}
        };
        frame.encode(b);check(frame.equals(VaultNet.Frame.read(b))&&b.q.isEmpty(),"protocol 21 roundtrip");
        var state=VaultNet.class.getDeclaredField("latest");state.setAccessible(true);
        var client=net.minecraft.client.Minecraft.m_91087_();
        client.f_91073_=new AimTest.Ground();client.f_91074_=new ClientTest.Hero();
        state.set(null,frame);
        var hud=new AimTest.Hud();hud.draw();
        check(hud.has("火焰箭")&&hud.has("自动开"),"HUD");check(hud.has("共鸣")&&hud.has("8s"),"resonance HUD");
        AimTest.tab(1);hud.draw();check(hud.has("法力 101")&&hud.has("魔法飞弹")&&hud.has("治疗"),"spell list");check(hud.has("元素共鸣")&&hud.has("1/3"),"upgrade sheet");
        System.out.println("Pass (no Iron classes): standalone startup, manual fallback, auto shock, save, stale inputs, HUD, protocol 21.");
    }
}
