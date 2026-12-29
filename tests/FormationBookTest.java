package io.embercrypt;

import java.util.ArrayDeque;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.simple.SimpleChannel;
import static io.embercrypt.CombatTest.check;
import static io.embercrypt.PickerTest.click;
import static io.embercrypt.PickerTest.press;

/** Render and interact with the client using exactly the data sent by the server. */
public class FormationBookTest {
    static class Wire extends FriendlyByteBuf {
        final ArrayDeque<Integer> data=new ArrayDeque<>();
        public FriendlyByteBuf m_130130_(int n){data.add(n);return this;}
        public int m_130242_(){return data.remove();}
    }
    static void deliver(int offer,int ranks)throws Exception{
        var frame=new VaultNet.Frame(22,2,49,2,1,offer,0,0,0,0,0,36,-512,4,8,-1,2,3,
                CombatStats.EMPTY,Skill.Panel.EMPTY,0x315,0,-1,Sigil.SCAR|5,ranks);
        var wire=new Wire();
        frame.encode(wire);
        var received=VaultNet.Frame.read(wire);
        check(received.equals(frame)&&wire.data.isEmpty(),"independent runes, sigils, formations and offer");
        var state=VaultNet.class.getDeclaredField("latest");
        state.setAccessible(true);state.set(null,received);
    }
    static void sent(int slot,int offer){
        var action=new VaultNet.Action(slot,offer);
        check(action.equals(SimpleChannel.last),"sent choice "+slot);
        var wire=new Wire();
        action.encode(wire);
        check(action.equals(VaultNet.Action.read(wire))&&wire.data.isEmpty(),"choice preserves draft and room");
        SimpleChannel.last=null;
    }
    static void draft(AimTest.Hud hud)throws Exception{
        var rng=new Random(901);
        // Bit 16 also appears in shop offers and in floor 6-8 formation room numbers.
        deliver(VaultNet.SHOP,0);hud.draw();
        click(200,155);sent(3,VaultNet.SHOP);
        press(VaultKeys.REROLL);sent(3,VaultNet.SHOP);
        int ranks=Formation.STAR.raise(0);
        int offer=Formation.draw(22,ranks,0,rng);
        deliver(offer,ranks);hud.draw();
        check(hud.has("选择星阵")&&hud.has("强化")&&hud.has("配对")&&hud.has("新阵")
                &&hud.has("重抽 8")&&!hud.has("进入下一间"),"three kinds of cards replace crossing");
        for(int i=0;i<3;i++){
            var star=Formation.card(offer,i);
            check(hud.has(star.title)&&hud.has(star.trigger)&&hud.has(star.benefit(star.rank(ranks)+1)),"next rank");
            press(49+i);sent(i,offer);
            click(83+117*i,57);sent(i,offer);hud.draw();
            check(hud.has(star.detail)&&hud.has(star.pairEffect),"hover and click match the card");
        }
        click(200,155);sent(VaultNet.REROLL,offer);
        press(VaultKeys.REROLL);sent(VaultNet.REROLL,offer);
        int next=Formation.draw(22,ranks,offer,rng);
        deliver(next,ranks);hud.draw();
        check(hud.has("已重抽")&&!hud.has("重抽 8"),"rerolled cards");
        click(200,155);press(VaultKeys.REROLL);
        check(SimpleChannel.last==null,"second reroll blocked with both inputs");
        press(50);sent(1,next);
    }
    static void book(AimTest.Hud hud)throws Exception{
        int ranks=Formation.DAWN.raise(Formation.STAR.raise(Formation.RAIN.raise(0)));
        deliver(0,ranks);press(73);press(53);hud.draw();
        check(hud.has("星阵")&&hud.has("3 / 8")&&hud.has("1 / 4")&&hud.has("配对已激活"),"fifth tab");
        press(52);hud.draw();check(hud.has("已刻印"),"sigils remain accessible");
        click(310,62);hud.draw();check(hud.has("配对已激活"),"fifth tab by click");
        for(var star:Formation.values()){
            int n=star.ordinal();
            click(72+n%4*30,94+n/4*30);hud.draw();
            check(hud.has(star.title)&&hud.has(star.trigger)&&hud.has(star.pairEffect)
                    &&hud.has(star.linked(ranks)?"配对已激活":"尚未配对"),"grid and pair "+star);
            click(101,177);hud.draw();
            check(hud.has(star.partner().trigger)&&hud.has(star.partner().benefit(star.partner().rank(ranks)+1)),
                    "partner link "+star);
        }
        deliver(0,Formation.MASK);hud.draw();
        check(hud.has("已达上限")&&hud.has("4 / 4"),"all eight slots including high bits");
        press(73);hud.draw();check(!hud.has("烬石图鉴"),"close book");
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        var mc=Minecraft.m_91087_();mc.f_91073_=new AimTest.Ground();mc.f_91074_=new ClientTest.Hero();
        var hud=new AimTest.Hud();
        draft(hud);book(hud);
        System.out.println("Pass (HUD doubles): formation frames and actions, three cards, keyboard and mouse, reroll lockout, fifth tab, all eight partner links and maximum ranks.");
    }
}
