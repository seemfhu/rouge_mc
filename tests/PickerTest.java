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
        int ids=Skill.PYRE.bit()|Skill.COMET.bit()|Skill.GLACIER.bit();
        var slot=new Skill.Panel(Skill.FIRE,1|Skill.FIRE.bit()|Skill.FLARE.bit(),2,90,10,0,false,false,Skill.Status.READY,
                Skill.FLARE,Discipline.FIRE,1,Skill.ALL,Spec.PYRE,Spec.NONE,false,0,ids);
        state.set(null,frame(2,0,slot));VaultView.tick(tick);
        var hud=new AimTest.Hud();hud.draw();
        check(!hud.has("双槽重铸"),"no intro picker");
        click(317,17);hud.draw();
        check(hud.has("双槽重铸")&&hud.has("陨火天雨")&&hud.has("本局剩余 1 次"),"three recipes on request");
        SimpleChannel.last=null;click(285,165);click(87,103);press(49);press(90);
        check(SimpleChannel.last==null,"must select a slot");
        click(238,66);click(108,103);hud.draw();
        check(hud.has("爆炎射击 → 陨火天雨")&&hud.has("烈焰")&&SimpleChannel.last==null,"preview does not spend credit");
        click(280,165);
        PathHudTest.sent(VaultNet.REFORGE,Reforge.request(Skill.FIRE,Skill.FLARE,true,Skill.PYRE));
        press(79);click(78,66);click(203,103);SpecHudTest.right();
        check(SimpleChannel.last==null,"cancel preserves build");
        press(79);click(179,191);
        PathHudTest.sent(VaultNet.STANCE,Doctrine.HAWK.ordinal());
        state.set(null,frame(1,0,slot));VaultView.tick(tick);hud.draw();
        check(hud.has("战斗中仅供查看"),"combat lock");
        click(78,66);click(203,103);click(282,165);click(179,191);
        check(SimpleChannel.last==null,"no transactions in combat");
        state.set(null,frame(2,VaultNet.STYLE,slot));VaultView.tick(tick);hud.draw();
        check(hud.has("本局战法")&&!hud.has("双槽重铸"),"rewards take precedence");
        state.set(null,frame(2,0,slot.options(-1)));press(79);hud.draw();
        check(hud.has("本局已用完")&&!hud.has("陨火天雨"),"spent credit hides options");
        new PathHudTest.Small().draw();
        System.out.println("Pass (HUD doubles): slot and recipe preview, explicit commit, cancel, stance, combat lock, spent and reward precedence.");
    }
}
