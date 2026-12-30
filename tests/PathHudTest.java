package io.embercrypt;

import io.embercrypt.client.VaultView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.network.simple.SimpleChannel;
import static io.embercrypt.CombatTest.check;
import static io.embercrypt.PickerTest.*;

/** Drive the same key, pointer, render and packet paths used by the overlay. */
public class PathHudTest {
    static class Small extends AimTest.Hud {
        public int m_280182_(){return 320;}
        public int m_280488_(Font font,String text,int x,int y,int color){
            int width=text.chars().map(c->c<128?6:9).sum();
            check(x+width<=320&&y+9<=240,"small screen overflow "+text);
            return super.m_280488_(font,text,x,y,color);
        }
    }
    static void sent(int key,int arg){
        check(new VaultNet.Action(key,arg).equals(SimpleChannel.last),"wrong input "+key+" "+arg);
        SimpleChannel.last=null;
    }
    static Skill.Panel build(Skill reserve){
        int learned=Skill.SHOCK.bit()|Skill.FIRE.bit()|Skill.GLACIER.bit();
        if(reserve!=null)learned|=reserve.bit();
        return new Skill.Panel(Skill.FIRE,learned,1,-1,0,0,false,false,Skill.Status.OFF,reserve,Discipline.FIRE,1,learned);
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        var mc=Minecraft.m_91087_();mc.f_91073_=new AimTest.Ground();mc.f_91074_=new ClientTest.Hero();
        var state=VaultNet.class.getDeclaredField("latest");state.setAccessible(true);
        var tick=new TickEvent.ClientTickEvent();tick.phase=TickEvent.Phase.END;
        var hud=new AimTest.Hud();
        var open=frame(0,VaultNet.PATH,Skill.Panel.EMPTY);
        state.set(null,open);VaultView.tick(tick);hud.draw();
        check(hud.has("选择流派")&&!hud.has("重抽"),"four paths first");
        SimpleChannel.last=null;press(74);hud.draw();
        check(hud.has("选择流派")&&!hud.has("本局首领"),"path selection precedes J");
        press(VaultKeys.REROLL);click(200,155);
        check(SimpleChannel.last==null,"no opening reroll");
        for(int i=0;i<4;i++){
            var path=Discipline.at(i);
            check(hud.has(path.title)&&hud.has(path.starter.title)&&hud.has(path.talent)&&hud.has(path.detail),"path card "+path);
            press(49+i);sent(i,VaultNet.PATH);
            click(121+i%2*146,80+i/2*69);sent(i,VaultNet.PATH);
            hud.draw();check(hud.has(path.rankText(1)),"hover details "+path);
        }
        state.set(null,frame(0,0,build(null)));VaultView.tick(tick);hud.draw();
        check(!hud.has("选择法术"),"no automatic O panel after choosing a path");
        int offer=Study.preview(Study.FLARE,Study.TALENT,Study.COMET);
        var growth=frame(2,offer,build(null));
        state.set(null,growth);hud.draw();
        check(hud.has("天赋升级")&&hud.has("火焰斩击")&&hud.has("爆炎射击")&&hud.has("引星术")&&hud.has("装入副槽"),"first upgrade");
        SimpleChannel.last=null;press(74);hud.draw();
        check(hud.has("天赋升级")&&!hud.has("本局首领"),"growth selection precedes J");
        press(52);press(VaultKeys.REROLL);
        check(SimpleChannel.last==null&&!hud.has("重抽"),"no fourth growth option");
        for(int i=0;i<3;i++){
            press(49+i);sent(i,offer);
            click(104+i*97,104);sent(i,offer);hud.draw();
            if(i==1)check(hud.has(Discipline.FIRE.rankText(1)),"compare current talent");
            else check(hud.has(Discipline.link(Skill.FIRE,Study.card(offer,i).skill)),"reward link preview");
        }
        state.set(null,frame(2,offer,build(Skill.GLACIER)));hud.draw();
        check(hud.has("存入法术库")&&!hud.has("装入副槽"),"full slots");
        state.set(null,frame(2,Study.preview(Study.HEAL,Study.TALENT,Study.COMET),build(null)));hud.draw();
        check(hud.has("存入法术库"),"manual healing cannot fill reserve");

        var paired=frame(1,0,build(Skill.FLARE));
        String link=Discipline.link(Skill.FIRE,Skill.FLARE);
        state.set(null,paired);press(79);hud.draw();
        check(hud.has("1/2")&&hud.has("主动 2 槽"),"old picker page first");
        click(272,37);hud.draw();
        check(hud.has("2/2")&&hud.has("未学")&&hud.has(link)&&hud.has("3 秒"),"click page and current link");
        for(int i=8;i<Skill.ORDER.size();i++)check(hud.has(Skill.ORDER.get(i).title),"page two skill "+i);
        SimpleChannel.last=null;press(49);press(55);press(56);click(104,71);
        check(SimpleChannel.last==null,"unlearned and blank hotkeys are inert");
        press(263);hud.draw();check(hud.has("1/2"),"left arrow");
        press(262);hud.draw();check(hud.has("2/2"),"right arrow");
        press(52);sent(VaultNet.SELECT,(Skill.FIRE.ordinal()<<8)|Skill.GLACIER.ordinal());
        press(79);click(291,200);click(220,37);hud.draw();
        check(hud.has("2/2")&&hud.has("选副法术"),"reserve mode across pages");
        click(258,112);sent(VaultNet.RESERVE,(Skill.FIRE.ordinal()<<8)|Skill.GLACIER.ordinal());
        press(73);press(50);hud.draw();
        check(hud.has("火焰斩击")&&hud.has(Discipline.FIRE.rankText(2))&&hud.has(link),"skills tab and next rank");
        click(71,124);hud.draw();check(hud.has("法术分裂"),"runes remain selectable");
        click(80,90);hud.draw();check(hud.has("火焰斩击"),"back to talent");
        var tiny=new Small();tiny.draw();press(79);tiny.draw();press(262);tiny.draw();
        state.set(null,open);tiny.draw();state.set(null,growth);tiny.draw();
        System.out.println("Pass (HUD doubles): four paths, growth previews, no reroll, two spell pages, learned gates, reserve links, talent tab and 320x240 bounds.");
    }
}
