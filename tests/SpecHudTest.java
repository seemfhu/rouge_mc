package io.embercrypt;

import io.embercrypt.client.VaultView;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.network.simple.SimpleChannel;
import static io.embercrypt.CombatTest.check;
import static io.embercrypt.PathHudTest.sent;
import static io.embercrypt.PickerTest.*;

/** Exercise the live overlay state machine with both tiny and normal GUI coordinates. */
public class SpecHudTest {
    static VaultNet.Frame run(int offer,Spec major,Spec minor,boolean awakened){
        Discipline path=major==Spec.NONE?Discipline.FIRE:major.path;
        Skill a=path.starter,b=major==Spec.NONE?null:major.spell;
        int learned=1|a.bit()|major.spell.bit()|minor.spell.bit();
        var slot=new Skill.Panel(a,learned,2,-1,0,0,true,false,Skill.Status.OFF,b,path,2,learned,
                major,minor,awakened,2|(1<<21));
        int room=offer==0?12:Spec.room(offer);
        return new VaultNet.Frame(room,2,12,2,Relics.EDGE.bit()|Relics.EMBER.bit(),offer,0,0,0,0,0,0,0,0,0,0,0,0,
                CombatStats.EMPTY,slot,0,0,-1,0,Formation.WINGS.raise(0));
    }
    static void right(){
        VaultView.mouse(new InputEvent.MouseButton.Pre(){
            public int getAction(){return 1;}
            public int getButton(){return 1;}
        });
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        var mc=Minecraft.m_91087_();mc.f_91073_=new AimTest.Ground();mc.f_91074_=new ClientTest.Hero();
        var latest=VaultNet.class.getDeclaredField("latest");latest.setAccessible(true);
        var tick=new TickEvent.ClientTickEvent();tick.phase=TickEvent.Phase.END;
        var hud=new AimTest.Hud();
        var tiny=new FieldGuideTest.Small();
        var small=new PathHudTest.Small();
        int first=Spec.preview(3,Spec.BRAND,Spec.PYRE,Spec.NONE);
        int second=Spec.preview(12,Spec.BRAND,Spec.THORN,Spec.HAIL);
        latest.set(null,run(first,Spec.NONE,Spec.NONE,false));VaultView.tick(tick);hud.draw();
        SimpleChannel.last=null;
        press(51);press(52);press(74);press(79);press(VaultKeys.REROLL);right();hud.draw();
        check(SimpleChannel.last==null&&hud.has("选择主专精")&&!hud.has("重抽")&&!hud.has("本局首领"),"two picks only");
        for(int i=0;i<2;i++){
            Spec s=Spec.card(first,i);
            click(122+147*i,100);sent(i,first);hud.draw();
            check(hud.has(s.title)&&hud.has(s.effect)&&hud.has(s.spell.title)&&hud.has(s.spell.summary()),"specialization "+s);
            check(hud.has(s.set.title)&&hud.has(s.partner.title)&&hud.has(s.bonus),"hover alignment "+s);
            press(49+i);sent(i,first);
        }
        tiny.draw();small.draw();
        latest.set(null,run(second,Spec.BRAND,Spec.NONE,false));hud.draw();
        press(74);press(52);press(VaultKeys.REROLL);hud.draw();
        check(SimpleChannel.last==null&&hud.has("觉醒或兼修")&&hud.has(Spec.BRAND.upgrade)&&hud.has("天赋 +1"),"awakening");
        for(int i=0;i<3;i++){
            var s=Spec.card(second,i);
            click(99+98*i,104);sent(i,second);hud.draw();
            check(hud.has(s.bonus)&&hud.has(s.set.title)&&hud.has(s.partner.title),"inspect branch "+s);
            if(i>0)check(hud.has(s.spell.title)&&hud.has("赠术存入法术库"),"minor spell "+s);
            press(49+i);sent(i,second);
        }
        tiny.draw();small.draw();

        latest.set(null,run(0,Spec.NONE,Spec.NONE,false));press(73);press(50);hud.draw();
        check(hud.has("专精")&&hud.has(Discipline.FIRE.talent),"skills tab");
        click(233,39);press(74);hud.draw();
        check(hud.has("返回技能")&&hud.has("第 2 层")&&hud.has(Spec.PYRE.title)&&!hud.has("本局首领"),"first fork preview");
        latest.set(null,run(0,Spec.BRAND,Spec.NONE,false));hud.draw();
        check(hud.has("第 5 层")&&hud.has("觉醒预览")&&hud.has(Spec.BRAND.upgrade),"second fork preview");
        latest.set(null,run(0,Spec.BRAND,Spec.HAIL,false));hud.draw();
        check(hud.has("充能 2/3")&&hud.has("充能 1/2")&&hud.has("已契合")&&hud.has(Spec.BRAND.bonus),"progress and set bonus");
        press(262);hud.draw();
        check(hud.has(Spec.HAIL.bonus)&&hud.has("已学"),"browse passive bonus");
        tiny.draw();small.draw();hud.draw();
        right();hud.draw();check(hud.has("烬石图鉴")&&hud.has("技能强化"),"right returns to book");
        click(233,39);hud.draw();click(78,36);hud.draw();
        check(hud.has("技能强化")&&SimpleChannel.last==null,"return button is read-only");
        latest.set(null,run(0,Spec.ORBIT,Spec.NONE,true));hud.draw();
        check(hud.has("每 2 秒"),"awakened link in book");
        click(233,39);hud.draw();check(hud.has("已觉醒")&&hud.has(Spec.ORBIT.upgrade),"awakened effect");
        check(hud.has("联动触发")&&!hud.has("充能 0/1"),"orbit trigger instead of an empty gauge");
        click(252,95);press(79);press(263);press(74);hud.draw();
        check(hud.has("独立冷却 5.4s"),"learned exclusive cooldown");
        check(hud.has("3/3")&&hud.has("专属法术")&&hud.has("未学")&&hud.has("2 秒"),"wrap picker, keep J out, link reduction");
        for(int i=0;i<8;i++){
            var s=Spec.read(i+1);
            check(hud.has(s.spell.title)&&hud.has(s.spell.summary()),"catalog "+s);
        }
        press(49);click(108,69);hud.draw();
        check(SimpleChannel.last==null&&hud.has(Spec.BRAND.title)&&hud.has("独立冷却 3.2s"),"locked exclusive name and cooldown");
        press(262);hud.draw();check(hud.has("1/3"),"third page wraps");
        press(262);press(55);press(56);hud.draw();
        check(SimpleChannel.last==null&&hud.has("2/3")&&!hud.has(Skill.BRAND.title),"no spill into second page");
        click(272,37);small.draw();hud.draw();
        press(52);sent(VaultNet.SELECT,(Skill.ARCANE.ordinal()<<8)|Skill.ORBIT.ordinal());
        latest.set(null,run(0,Spec.BRAND,Spec.HAIL,false));
        press(79);click(291,200);click(220,37);hud.draw();
        check(hud.has("3/3")&&hud.has("选副法术"),"reserve and left arrow");
        click(256,152);sent(VaultNet.RESERVE,(Skill.FIRE.ordinal()<<8)|Skill.HAIL.ordinal());
        System.out.println("Pass (HUD doubles): specializations, 2/3-way choices, charge, sets, passive bonuses, awakening, J isolation, 8 exclusive skills and compact layouts.");
    }
}
