package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Blessings.Card;
import io.embercrypt.Tactics.*;
import io.embercrypt.VaultNet.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.simple.SimpleChannel;
import static io.embercrypt.client.WaterHudTest.*;

/** Render real views at the minimum HUD size, then click actual labels and verify packets. */
public final class TacticalScreenTest {
    private static final Minecraft MC=Minecraft.m_91087_();
    static void sentDecision(int action,int token,int value)throws Exception{
        var msg=SimpleChannel.last;
        check(msg!=null&&msg.getClass().getSimpleName().equals("Decision"),"decision "+msg);
        var fields=msg.getClass().getRecordComponents();
        int[] expected={action,token,value};
        for(int i=0;i<3;i++){
            var m=fields[i].getAccessor();m.setAccessible(true);
            check((int)m.invoke(msg)==expected[i],"bad field "+fields[i]+" "+msg);
        }
        check(MC.f_91080_==null,"modal not closed");
        SimpleChannel.last=null;
    }
    static final class View extends GuiGraphics {
        final int w,h;final List<int[]> boxes=new ArrayList<>();final Map<String,int[]> labels=new LinkedHashMap<>();
        ItemStack hover;
        View(int width,int height){w=width;h=height;}
        public int m_280182_(){return w;}
        public int m_280206_(){return h;}
        public int m_280488_(Font f,String s,int x,int y,int color){
            int b=x+f.m_92895_(s);
            check(x>=0&&y>=0&&b<=w&&y+8<=h,"outside "+w+" "+s);
            for(int[] box:boxes)check(x>=box[2]||b<=box[0]||y>=box[1]+8||box[1]>=y+8,
                "overlap "+w+" "+s+" at "+x+","+y+" "+labels.keySet());
            boxes.add(new int[]{x,y,b});labels.putIfAbsent(s,new int[]{x+1,y+4});return 0;
        }
        public void m_280153_(Font font,ItemStack stack,int x,int y){hover=stack;}
        public void m_280480_(ItemStack stack,int x,int y){labels.putIfAbsent("#"+stack.type,new int[]{x+7,y+7});}
        void show(){show(-1,-1);}
        void show(int x,int y){
            boxes.clear();labels.clear();hover=null;
            check(!MC.f_91080_.m_7043_(),"cannot pause server");
            MC.f_91080_.m_88315_(this,x,y,.5f);
        }
        int[] at(String text){
            check(labels.containsKey(text),"Missing "+text+" in "+labels.keySet());return labels.get(text);
        }
        void click(String text){int[] p=at(text);MC.f_91080_.m_6375_(p[0],p[1],0);}
        void key(int n){MC.f_91080_.m_7933_(n,0,0);}
    }
    static Sheet sheet(int mode,int flags){
        var options=List.of(item(6),item(7,Weapon.AXE),item(8,Weapon.BOW),item(9,Weapon.SPELL),item(10,Weapon.SPELL));
        if(mode==Tactics.BOOK)options=options.subList(2,3);
        return new Sheet(77,mode,ORIGIN,options,options.stream().map(c->new Stats(2400,1800,c.id()*100,168,2600,20500,10650)).toList(),
            List.of(item(13).icon(),item(14).icon(),item(15).icon(),item(16).icon(),ItemStack.f_41583_),
            java.util.stream.IntStream.range(20,68).mapToObj(i->item(i).icon()).toList(),flags);
    }
    private static void exercise(int w,int h)throws Exception{
        View g=new View(w,h);
        Frame f=frame(0,2,0);
        var list=Arrays.stream(Card.values()).map(c->c.rare()?0:1).toList();
        set("latest",f);
        set("water",new Water(ORIGIN,0,3,5,false,List.of(),List.of(),list));
        var preparation=sheet(Tactics.PREP,0);
        TacticalScreen.open(new Sheet(77,Tactics.BOOK,ORIGIN,preparation.choices().subList(3,4),
            preparation.stats().subList(3,4),preparation.gear(),preparation.charms(),0));
        g.show();g.at("星海落瀑");g.key(69);
        TacticalScreen.open(preparation);g.show();
        g.key(51);g.show();g.at("奥术祝福总等级 2 → 魔法箭 · 5 → 星海落瀑");g.key(49);g.show();
        g.at("出征准备");g.at("9");g.at("弓  ·  敬请期待");g.at("剑与斧  ·  敬请期待");
        g.click("→");g.show();g.at("10");int[] place=g.at("#10");
        g.show(place[0],place[1]);check(g.hover!=null&&g.hover.type==10,"real item tooltip");
        g.key(50);g.show();g.at("10");
        check(SimpleChannel.last==null,"preview is local");
        g.click("确认出征");sentDecision(Tactics.CONFIRM,77,10);
        TacticalScreen.open(sheet(Tactics.REPLAY,15));g.show();g.at("返回结算");
        g.key(256);sentDecision(Tactics.CANCEL,77,0);
        TacticalScreen.open(sheet(Tactics.PREP,Tactics.RESUME));g.show();
        g.key(262);g.key(257);sentDecision(Tactics.CONFIRM,77,10);
        TacticalScreen.open(new Sheet(78,Tactics.PREP,ORIGIN,List.of(new Loadout.Choice(15,Weapon.SPELL,ItemStack.f_41583_)),
            preparation.stats().subList(3,4),preparation.gear(),List.of(),0));
        g.show();g.at("基础法术书");g.at("仅本局生效");g.key(257);sentDecision(Tactics.CONFIRM,78,15);
        TacticalScreen.open(new Sheet(79,Tactics.PREP,ORIGIN,List.of(),List.of(),
            Collections.nCopies(5,ItemStack.f_41583_),List.of(),Tactics.NO_SPACE));
        g.show();g.at("没有可用法术书");g.key(257);check(SimpleChannel.last==null,"cannot confirm empty loadout");
        g.click("返回整理");sentDecision(Tactics.CANCEL,79,0);
        TacticalScreen.open(sheet(Tactics.BOOK,0));g.show();
        g.key(264);g.show();check(!g.labels.containsKey("#20"),"next charm page");
        g.click("祝福");g.show();g.at("暴击率 +8%");
        for(int i=0;i<list.size();i++){g.key(264);g.show();}
        g.click("进化");g.show();g.at("可进化");g.at("等待选中进化卡");
        g.key(264);g.show();g.at("还缺 跳电 1/2");
        g.key(69);check(MC.f_91080_==null&&SimpleChannel.last==null,"E dismisses without leaving");
        TacticalScreen.open(sheet(Tactics.BOOK,0));g.show();g.click("退出地牢");g.show();
        check(SimpleChannel.last==null,"two-step leave");g.click("取消");g.show();g.click("退出地牢");g.show();
        g.click("确认离开");sentDecision(Tactics.LEAVE,ORIGIN,0);
        Frame done=frame(0,Journey.Phase.COMPLETE.ordinal(),0);
        TacticalScreen.victory(done);g.show();g.click("1  无尽挑战");sentDecision(Tactics.ENDLESS,ORIGIN,0);
        TacticalScreen.open(new Sheet(4,Tactics.END_WIN,ORIGIN,List.of(),List.of(),preparation.gear(),List.of(),0));
        g.show();g.at("水城宝匣  ×  4");g.at("八层通关   ·   无尽守住 3 层");
        g.click("1  再战一局");sentDecision(Tactics.REENTER,ORIGIN,0);
        TacticalScreen.victory(done);g.show();g.key(50);sentDecision(Tactics.LEAVE,ORIGIN,0);
    }
    public static void main(String[] args)throws Exception{
        MC.f_91074_=new LocalPlayer();set("channel",new SimpleChannel());
        exercise(256,180);exercise(320,240);exercise(427,240);exercise(854,480);
        System.out.println("Pass: tactical screens, 4 resolutions, loadout, real choices, local E tabs, all ranks, missing recipes, two-step leave, victory and replay.");
    }
}
