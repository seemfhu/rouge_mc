package io.embercrypt;

import io.embercrypt.client.VaultView;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.network.simple.SimpleChannel;
import static io.embercrypt.CombatTest.*;

public class PickerTest {
    static void press(int key){
        VaultView.key(new InputEvent.Key(){public int getAction(){return 1;} public int getKey(){return key;}});
    }
    static void click(int x,int y)throws Exception{
        for(String name:new String[]{"u","v"}){
            var f=VaultView.class.getDeclaredField(name);f.setAccessible(true);
            f.setDouble(null,name.equals("u")?x/200d-1:y/120d-1);
        }
        VaultView.mouse(new InputEvent.MouseButton.Pre(){
            public int getAction(){return 1;}
            public int getButton(){return 0;}
        });
    }
    static VaultNet.Frame frame(int phase,int offer,Skill.Panel slot){
        return new VaultNet.Frame(0,phase,3,4,0,offer,0,0,0,0,0,0,0,0,0,0,0,0,CombatStats.EMPTY,slot);
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        var client=Minecraft.m_91087_();client.f_91073_=new AimTest.Ground();client.f_91074_=new ClientTest.Hero();
        var state=VaultNet.class.getDeclaredField("latest");state.setAccessible(true);
        var tick=new TickEvent.ClientTickEvent();tick.phase=TickEvent.Phase.END;
        var slot=new Skill.Panel(Skill.SHOCK,31,1,-1,0,0,false,false);
        state.set(null,frame(0,0,slot));
        VaultView.tick(tick);
        var hud=new AimTest.Hud();hud.draw();
        check(hud.has("选择法术")&&hud.has("铁魔法已接入")&&hud.has("冰锥")&&hud.has("治疗"),"intro picker");
        SimpleChannel.last=null;click(258,80);
        check(new VaultNet.Action(VaultNet.SELECT,2).equals(SimpleChannel.last),"click ice");
        VaultView.tick(tick);hud.draw();check(!hud.has("选择法术"),"no repeat popup");
        click(317,17);hud.draw();check(hud.has("选择法术"),"HUD click opens");
        press(55);check(new VaultNet.Action(VaultNet.SELECT,4).equals(SimpleChannel.last),"key select heal");
        state.set(null,frame(1,0,new Skill.Panel(Skill.FIRE,3,1,100,10,0,false,false,Skill.Status.PARTIAL)));
        state.set(null,frame(1,0,new Skill.Panel(Skill.FIRE,Skill.ALL,2,40,10,0,false,false)));
        press(79);hud.draw();check(hud.has("猩红斩击")&&hud.has("闪电球")&&hud.has("副法术"),"expanded menu");
        click(291,200);hud.draw();check(hud.has("选副法术"),"reserve mode");
        press(50);check(new VaultNet.Action(VaultNet.RESERVE,258).equals(SimpleChannel.last),"choose secondary ice");
        press(79);press(56);check(new VaultNet.Action(VaultNet.SELECT,256).equals(SimpleChannel.last),"shock last");
        state.set(null,frame(1,0,new Skill.Panel(Skill.FIRE,3,1,100,10,0,false,false,Skill.Status.PARTIAL)));
        press(79);hud.draw();check(hud.has("部分法术可用")&&hud.has("不可用"),"partial");
        SimpleChannel.last=null;press(50);check(SimpleChannel.last==null,"disabled choice");
        press(56);check(new VaultNet.Action(VaultNet.SELECT,256).equals(SimpleChannel.last),"expected old skill");
        press(79);state.set(null,frame(2,VaultNet.STYLE,slot));VaultView.tick(tick);hud.draw();
        check(hud.has("本局战法")&&!hud.has("选择法术"),"rewards take precedence");
        state.set(null,frame(0,0,Skill.Panel.EMPTY));press(79);hud.draw();
        check(hud.has("未加载铁魔法")&&hud.has("/ember status"),"diagnostics without optional classes");
        System.out.println("Pass (HUD doubles): intro, click, direct selection, shortcut, disabled entries, reward precedence, missing mod.");
    }
}
