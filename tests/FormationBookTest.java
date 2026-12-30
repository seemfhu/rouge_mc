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
        // STAR upgrade, RAIN completes SKY, NEEDLE starts a new branch.
        int offer=0x10000000|(22<<12)|0x521;
        deliver(offer,ranks);hud.draw();
        check(hud.has("选择星阵")&&hud.has("强化")&&hud.has("双阵")&&hud.has("新阵")
                &&hud.has("重抽 8")&&!hud.has("进入下一间"),"three kinds of cards replace crossing");
        for(int i=0;i<3;i++){
            var star=Formation.card(offer,i);
            check(hud.has(star.title)&&hud.has(star.trigger)&&hud.has(star.benefit(star.rank(ranks)+1)),"next rank");
            press(49+i);sent(i,offer);
            click(83+117*i,57);sent(i,offer);hud.draw();
            check(hud.has(star.detail)&&Fusion.forStar(star).stream().anyMatch(recipe->hud.has(recipe.effect)),
                    "hover and click match the card");
        }
        click(200,155);sent(VaultNet.REROLL,offer);
        press(VaultKeys.REROLL);sent(VaultNet.REROLL,offer);
        int next=Formation.draw(22,ranks,offer,rng);
        deliver(next,ranks);hud.draw();
        check(hud.has("已重抽")&&!hud.has("重抽 8"),"rerolled cards");
        click(200,155);press(VaultKeys.REROLL);
        check(SimpleChannel.last==null,"second reroll blocked with both inputs");
        press(50);sent(1,next);
        int tripleOffer=0x10000000|(22<<12)|0x531;
        int two=Formation.RAIN.raise(ranks);
        deliver(tripleOffer,two);hud.draw();
        click(200,57);sent(1,tripleOffer);hud.draw();
        var unlocks=Fusion.unlockedBy(Formation.LANCE,two);
        check(hud.has("解锁三阵")&&hud.has(Fusion.TEMPEST.effect)&&hud.has("1/3"),"three-way unlock comes first");
        for(int i=0;i<unlocks.size();i++){
            var recipe=unlocks.get(i);
            check(hud.has(recipe.effect)&&hud.has(recipe.title),"preview "+recipe);
            for(var part:recipe.parts)check(hud.has(part.title),"preview ingredient "+part);
            press(262);hud.draw();
        }
        check(hud.has(Fusion.TEMPEST.effect),"forward wraps");
        press(263);hud.draw();
        check(hud.has(unlocks.get(unlocks.size()-1).effect)&&SimpleChannel.last==null,"browse without choosing");
    }
    static void book(AimTest.Hud hud)throws Exception{
        int ranks=Formation.LANCE.raise(Formation.STAR.raise(Formation.RAIN.raise(0)));
        deliver(0,ranks);press(73);press(53);hud.draw();
        check(hud.has("星阵")&&hud.has("3 / 8")&&hud.has("双阵 3/16")&&hud.has("三阵 1/8")
                &&hud.has(Fusion.TEMPEST.effect),"fifth tab");
        press(52);hud.draw();check(hud.has("已刻印"),"sigils remain accessible");
        click(267,62);hud.draw();check(hud.has("查看组合"),"fifth tab by click");
        for(var star:Formation.values()){
            int n=star.ordinal();
            click(72+n%4*30,94+n/4*30);hud.draw();
            check(hud.has(star.title)&&hud.has(star.trigger)&&hud.has(star.benefit(star.rank(ranks)+1)),
                    "star grid "+star);
            click(101,182);hud.draw();
            check(hud.has("切换星阵")&&hud.has(star.title),"open recipes for "+star);
            var recipes=Fusion.forStar(star);
            check(recipes.size()==7,"seven links per star");
            for(int i=0;i<recipes.size();i++){
                var recipe=recipes.get(i);
                click(100,88+i*16);hud.draw();
                check(hud.has(recipe.title)&&hud.has(recipe.effect)
                        &&hud.has(recipe.active(ranks)?"已激活":"尚缺 "+recipe.missing(ranks)+" 阵"),"details "+recipe);
                for(var item:recipe.parts)check(hud.has(item.title),"ingredient "+item);
                if(!recipe.active(ranks))check(hud.has("缺少"),"missing indicator");
            }
            // Leave the grid and confirm that the selected row remains pinned.
            click(230,48);hud.draw();
            check(hud.has(recipes.get(6).effect),"pinned recipe");
            press(53);
        }
        press(54);hud.draw();check(hud.has("切换星阵"),"sixth tab hotkey");
        press(262);hud.draw();check(hud.has("1/8")&&hud.has(Fusion.TEMPEST.effect),"wrap forward");
        press(263);hud.draw();check(hud.has("8/8"),"wrap back");
        click(328,91);hud.draw();check(hud.has("1/8"),"click next star");
        click(205,91);hud.draw();check(hud.has("8/8"),"click previous star");
        press(53);deliver(0,Formation.MASK);hud.draw();
        check(hud.has("已达上限")&&hud.has("双阵 16/16")&&hud.has("三阵 8/8"),"all ranks and links");
        click(315,62);hud.draw();check(hud.has("切换星阵")&&hud.has("已激活"),"sixth tab by click");
        press(73);hud.draw();check(!hud.has("烬石图鉴"),"close book");
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        var mc=Minecraft.m_91087_();mc.f_91073_=new AimTest.Ground();mc.f_91074_=new ClientTest.Hero();
        var hud=new AimTest.Hud();
        draft(hud);book(hud);
        System.out.println("Pass (HUD doubles): formation frames and actions, three cards, keyboard and mouse, reroll lockout, 5/6 tabs, all 56 recipe rows, three-way previews, missing ingredients, mouse and keyboard navigation, maximum ranks.");
    }
}
