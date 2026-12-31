package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.VaultNet.Frame;
import io.embercrypt.VaultNet.Water;
import java.util.*;
import net.minecraft.client.gui.*;
import net.minecraft.world.item.ItemStack;
import static io.embercrypt.FireCard.*;

public final class HudCheck extends GuiGraphics {
    final int w,h;
    Frame f;
    FireView v;
    static int cases;
    final Map<String,int[]> labels=new LinkedHashMap<>();
    final List<int[]> boxes=new ArrayList<>();
    HudCheck(int w,int h){this.w=w;this.h=h;}
    public int m_280182_(){return w;}
    public int m_280206_(){return h;}
    void check(boolean b,String msg){if(!b)throw new AssertionError(w+"x"+h+" "+msg+" "+labels.keySet());}
    public int m_280488_(Font font,String s,int x,int y,int color){
        int right=x+font.m_92895_(s);
        check(x>=0&&y>=0&&right<=w&&y+8<=h,"clip "+s);
        for(var a:boxes)check(x>=a[2]||right<=a[0]||y>=a[1]+8||a[1]>=y+8,"overlap "+s+" at "+x+","+y);
        boxes.add(new int[]{x,y,right});labels.put(s,new int[]{x+2,y+4});return 0;
    }
    void reset(){labels.clear();boxes.clear();cases++;}
    void set(String key,Object value)throws Exception{
        var a=VaultNet.class.getDeclaredField(key);a.setAccessible(true);a.set(null,value);
    }
    void scene(int token)throws Exception{
        v=FireView.view=new FireView();
        v.origin=42;v.offer=token;v.token=token;v.coins=97;v.price=6;v.level=3;
        v.mana=99;v.max=100;v.regen=4.5f;v.speed=1.1f;v.power=1.5f;v.cdr=.05f;v.crit=.38f;v.critDmg=1.8f;
        f=new Frame(0,2,97,0,0,token,0,0,0,0,0,1,42,0,0);
        set("latest",f);
        set("water",new Water(42,token,0,3,false,List.of(),List.of(),Collections.nCopies(Blessings.Card.values().length,0)));
    }
    void draw(){reset();WaterHud.render(this,w,h,f);}
    void cmd(int n){check(v.sent==n,"expected "+n+" got "+v.sent);v.sent=-1;}
    void click(String label,int action){
        var pos=labels.get(label);check(pos!=null,"no "+label);
        VaultView.u=2.*pos[0]/w-1;VaultView.v=2.*pos[1]/h-1;
        check(WaterHud.click(w,h,f),"got thru");cmd(action);
    }
    void tactical(int mode){
        ItemStack empty=ItemStack.f_41583_;
        var choices=List.of(new Loadout.Choice(1,Weapon.SPELL,new ItemStack(1,1,1)));
        var stats=List.of(new Tactics.Stats(2500,1875,0,0,2900,17500,10000));
        var data=new Tactics.Sheet(5,mode,42,choices,stats,Collections.nCopies(5,empty),List.of(),0);
        var screen=new TacticalScreen(data,null);
        reset();screen.m_88315_(this,-1,-1,0);
        if(mode!=Tactics.BOOK){check(labels.containsKey("出征准备"),"prep");return;}
        check(labels.containsKey("法强")&&labels.containsKey("咏速"),"stats");
        for(int tab=1;tab<=4;tab++){
            screen.m_7933_(49+tab,0,0);
            int count=FireHud.rows(v,tab).size();
            for(int i=0;i<count;i++){
                reset();screen.m_88315_(this,-1,-1,0);
                check(screen.total==count&&screen.row==i,"tab count");
                screen.m_7933_(264,0,0);
            }
        }
    }
    void run()throws Exception{
        scene(0);
        v.near=v.canOpen=true;draw();click("集市 J",4);
        for(int i=0;i<3;i++){
            var map=Atlas.generate(Moon.EXPEDITION+529,i);
            check(VoyageBar.tip(map,0,i+1).contains("集市"),"market route");
            check(VoyageBar.tip(map,0,6).contains("集市"),"exit market");
            check(VoyageBar.badge(map,0,6).equals("终点"),"exit label");
        }
        for(int i=0;i<=4;i++){
            v.form=i;v.awake=i>0;v.recovering=i>0;
            v.levels[14]=v.levels[15]=v.levels[17]=2;
            v.timers[0]=39;
            draw();tactical(Tactics.BOOK);
        }
        tactical(Tactics.PREP);
        reset();new TacticalScreen(null,f).m_88315_(this,-1,-1,0);
        check(labels.keySet().stream().noneMatch(s->s.contains("进化")),"legacy settlement");
        scene(122);
        v.shopping=true;
        draw();click("2  爆裂火球",-1);draw();click("进阶  30 金",7);
        v.form=2;draw();click("觉醒  60 金",10);
        v.awake=true;draw();click("4  焚天箭雨",-1);draw();click("重铸  20 金",9);click("离开 J",5);
        WaterHud.key(74,f);cmd(5);
        WaterHud.key(66,f);cmd(-1);
        v.shopping=false;
        for(int form=1;form<=4;form++){
            v.form=form;
            for(int id=0;id<21;id++){
                v.premium=id%2==0;
                v.hand=new int[]{id,(id+1)%21,(id+2)%21};
                v.levels[id]=id==3?3:0;
                draw();
                click(name(form,id),0);WaterHud.key(51,f);cmd(2);
                check(labels.keySet().stream().noneMatch(s->s.contains("…")),"truncated");
            }
        }
        v.hand=new int[]{0};draw();click("月瞳",0);
        v.hand=new int[]{18,19,20};v.levels[14]=v.levels[15]=v.levels[16]=3;
        draw();click("灼烧",0);
        v.pending=18;draw();click("引雷",11);click("焰涌",12);click("引燃",13);click("返回选牌",14);
        v.offer++;draw();WaterHud.key(49,f);cmd(-1);
    }
    public static void main(String[] argv)throws Exception{
        for(int[] dims:new int[][]{{320,180},{360,200},{400,240},{640,360}})new HudCheck(dims[0],dims[1]).run();
        System.out.println(cases+" fire GUI checks passed");
    }
}
