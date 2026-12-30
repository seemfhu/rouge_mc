package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Blessings.Card;
import io.embercrypt.VaultNet.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.simple.SimpleChannel;

/** Exercise the real rendered coordinates. No client-supplied stack is sent to the server. */
public final class WaterHudTest {
    static final int ORIGIN=45;
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static void set(String field,Object value)throws Exception{
        var f=VaultNet.class.getDeclaredField(field);f.setAccessible(true);f.set(null,value);
    }
    static void sent(int key,int token){
        check(new Action(key,token).equals(SimpleChannel.last),"sent "+SimpleChannel.last);
        SimpleChannel.last=null;
    }
    static Frame frame(int offer,int phase,int hunt){
        return frame(offer,phase,hunt,0);
    }
    static Frame frame(int offer,int phase,int hunt,int gold){
        var f=new Frame(10,phase,gold,0,0,offer,0,0,0,0,0,0,ORIGIN,0,0);
        return new Frame(10,phase,gold,0,0,offer,0,0,0,0,0,0,ORIGIN,0,0,0,0,0,f.stats(),f.skills(),0,0,hunt)
            .route(0x82ed0001,Moon.WEST,Moon.mark(0,Moon.WEST));
    }
    static Loadout.Choice item(int id){return item(id,Weapon.SWORD);}
    static Loadout.Choice item(int id,Weapon type){
        var stack=new ItemStack(id,1,1){
            public Component m_41786_(){return new Component(){public String getString(){return "霜月长剑";}};}
            public boolean m_41793_(){return id==21;}
            public int m_41776_(){return 250;}
            public int m_41773_(){return id;}
        };
        return new Loadout.Choice(id,type,stack);
    }
    static final class Canvas extends GuiGraphics{
        final int w,h;
        Map<String,int[]> labels=new HashMap<>();
        ItemStack tooltip;
        int updates;
        Canvas(int w,int h){this.w=w;this.h=h;}
        public int m_280182_(){return w;}
        public int m_280206_(){return h;}
        public int m_280488_(Font font,String s,int x,int y,int color){
            check(x>=0&&y>=0&&x+font.m_92895_(s)<=w&&y+8<=h,"off screen "+s+" at "+x+","+y);
            labels.putIfAbsent(s,new int[]{x+2,y+3});return 0;
        }
        public void m_280153_(Font f,ItemStack stack,int x,int y){tooltip=stack;}
        public void m_280480_(ItemStack stack,int x,int y){
            labels.put("slot"+updates++,new int[]{x+8,y+8});
        }
        void point(int x,int y){VaultView.u=x*2d/w-1;VaultView.v=y*2d/h-1;}
        void point(String s){
            int[] at=labels.get(s);check(at!=null,"missing "+s+" in "+labels.keySet());
            point(at[0],at[1]);
        }
        void click(String s){
            point(s);check(WaterHud.click(w,h,VaultNet.frame()),"click "+s);
        }
        void paint(){
            labels.clear();updates=0;tooltip=null;
            VaultHud.render(this,VaultNet.frame());
        }
    }
    static void exercise(int w,int h)throws Exception{
        var canvas=new Canvas(w,h);
        var ranks=new ArrayList<Integer>(Collections.nCopies(Card.values().length,0));
        ranks.set(Card.CHANCE.ordinal(),2);
        var equips=List.of(item(20),item(21),item(22),item(23,Weapon.AXE),item(24,Weapon.BOW),item(25,Weapon.SPELL),item(26,Weapon.BOW));
        var start=frame(-1,0,0);set("latest",start);
        set("water",new Water(ORIGIN-1,-1,0,1,false,equips,List.of(),ranks));
        canvas.paint();WaterHud.key(49,start);
        check(canvas.labels.isEmpty()&&SimpleChannel.last==null,"ignore stale offer");
        set("water",new Water(ORIGIN,-1,0,1,false,equips,List.of(),ranks));
        canvas.paint();
        check(canvas.labels.containsKey("霜月长剑")&&canvas.updates==3,"weapon name, all classes visible");
        check(canvas.labels.containsKey("剑势")&&canvas.labels.containsKey("魔力共鸣")&&canvas.labels.containsKey("猎手本能"),"passives");
        canvas.point("slot0");canvas.paint();
        check(canvas.tooltip==equips.get(0).icon(),"native item hover");
        canvas.click("→");check(SimpleChannel.last==null,"cycle only");
        canvas.point("slot0");canvas.paint();
        check(canvas.tooltip==equips.get(1).icon(),"real tooltip after switching within family");
        canvas.click("slot0");sent(VaultNet.EQUIP,21);
        WaterHud.key(262,start);WaterHud.key(262,start);
        canvas.paint();check(canvas.labels.containsKey("崩山"),"axes share one column");
        WaterHud.key(49,start);sent(VaultNet.EQUIP,23);
        canvas.click("→");WaterHud.key(49,start);sent(VaultNet.EQUIP,20);
        // Keyboard can cycle another family without any mouse motion.
        WaterHud.key(264,start);WaterHud.key(263,start);canvas.paint();
        WaterHud.key(50,start);sent(VaultNet.EQUIP,26);
        WaterHud.key(51,start);sent(VaultNet.EQUIP,25);
        var sorted=List.of(equips.get(4),equips.get(6),equips.get(3),equips.get(5));
        set("water",new Water(ORIGIN,-1,0,1,false,sorted,List.of(),ranks));
        canvas.paint();canvas.click("slot0");sent(VaultNet.EQUIP,26);
        canvas.click("slot1");sent(VaultNet.EQUIP,23);
        set("water",new Water(ORIGIN,-1,0,1,false,List.of(item(27,Weapon.SPELL)),List.of(),ranks));
        canvas.paint();check(canvas.updates==1,"only actual families");
        WaterHud.key(50,start);check(SimpleChannel.last==null,"blank choice ignored");
        WaterHud.key(49,start);sent(VaultNet.EQUIP,27);
        set("water",new Water(ORIGIN,-1,0,1,false,List.of(),List.of(),ranks));
        canvas.paint();check(canvas.labels.containsKey("请装备法术书"),"empty hand");
        var draft=frame(29,2,0);set("latest",draft);
        set("water",new Water(ORIGIN,29,5,3,true,List.of(),List.of(Card.CHANCE,Card.CRIT,Card.ECLIPSE),ranks));
        canvas.paint();check(canvas.labels.containsKey(Card.ECLIPSE.requires()),"evolution recipe");
        canvas.click("1");sent(0,29);
        WaterHud.key(51,draft);sent(2,29);
        WaterHud.key(66,draft);check(SimpleChannel.last==null,"no combat during draft");
        for(int i=0;i<Card.values().length;i+=3){
            var all=Arrays.asList(Card.values());
            set("water",new Water(ORIGIN,29,5,3,true,List.of(),all.subList(i,Math.min(i+3,all.size())),ranks));
            canvas.paint();check(canvas.labels.keySet().stream().noneMatch(s->s.contains("…")),"all cards fit "+canvas.labels.keySet());
        }
        var spell=new ArrayList<>(ranks);
        spell.set(Card.STAR.ordinal(),3);
        set("water",new Water(ORIGIN,29,5,3,true,List.of(),List.of(Card.BOUNCE,Card.CHANCE,Card.DOUBLE),spell,6));
        canvas.paint();canvas.click("刷新  6 金");WaterHud.key(VaultKeys.REROLL,draft);
        check(SimpleChannel.last==null,"ignore unaffordable refresh");
        var funded=frame(29,2,0,6);set("latest",funded);
        canvas.paint();canvas.point("1");canvas.paint();
        check(canvas.labels.containsKey("选中觉醒 → 星海落瀑"),"predict crossing both ranks");
        canvas.click("刷新  6 金");sent(VaultNet.REROLL,29);
        WaterHud.key(VaultKeys.REROLL,funded);sent(VaultNet.REROLL,29);
        var auto=frame(0,1,0);set("latest",auto);
        set("water",new Water(ORIGIN,0,3,4,false,List.of(),List.of(),ranks));
        canvas.point(13,58);canvas.paint();
        check(canvas.labels.containsKey("每级 "+Card.CHANCE.detail),"blessing tooltip");
        check(canvas.labels.containsKey(Card.ECLIPSE.requires()+" → "+Card.ECLIPSE.title),"show reachable evolution");
        check(canvas.labels.containsKey("水闸 1/2")&&canvas.labels.containsKey("3/5"),"gates and xp");
        canvas.point(14,15);canvas.paint();
        check(canvas.labels.containsKey("徒手 · 剑势"),"passive on status hover");
        canvas.click("自动");sent(VaultNet.HUNT,0);
        var manual=frame(0,1,-1);set("latest",manual);
        WaterHud.key(66,manual);sent(VaultNet.HUNT,1);
        canvas.point(w/2,h/2);check(!WaterHud.click(w,h,manual),"playfield remains clickable");
        set("latest",frame(0,Journey.Phase.COMPLETE.ordinal(),0));canvas.paint();
        check(canvas.labels.keySet().stream().anyMatch(s->s.contains("挑战完成")&&s.contains("结算")),"finish");
    }
    public static void main(String[] args)throws Exception{
        Minecraft.m_91087_().f_91074_=new LocalPlayer();
        set("channel",new SimpleChannel());
        exercise(256,180);exercise(320,240);exercise(427,240);exercise(854,480);
        System.out.println("Water HUD OK: grouped gear, stable ids, passive and evolution cards, all details, hover, keys, clicks and completion in 4 resolutions");
    }
}
