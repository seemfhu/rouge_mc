package io.embercrypt.client;

import io.embercrypt.*;
import java.util.*;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.Journey.Phase.*;

/** Aim at the actual painted captions, not at coordinates copied from the card layout. */
public class AtlasHudTest {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private record Text(int x,int y,String label) {}
    private static final class Panel extends GuiGraphics {
        final int w,h;
        final List<Text> keys=new ArrayList<>();
        int strokes;
        String left,right;
        Panel(int w,int h){this.w=w;this.h=h;}
        public void m_280509_(int x,int y,int r,int b,int color){
            check(x>=0&&y>=42&&r>x&&b>y&&r<=w&&b<=h-45,"panel bounds");
            strokes++;
        }
        public int m_280488_(Font font,String text,int x,int y,int tint){
            check(x>=0&&y>=42&&x<w&&y<h-45,"caption bounds");
            if(text.startsWith("←"))left=text;
            if(text.endsWith("→"))right=text;
            if(text.equals("N")||text.equals("M")||text.equals(","))keys.add(new Text(x,y,text));
            return 0;
        }
        int at(VaultNet.Frame f,int x,int y){
            VaultView.u=2d*x/w-1;VaultView.v=2d*y/h-1;
            return VaultHud.nextChoice(w,h,f);
        }
    }
    private static VaultNet.Frame frame(Atlas plan,Atlas.Node a,Journey.Phase phase,int offer){
        return new VaultNet.Frame(a.room(),phase.ordinal(),10,3,0,offer,0,0,0,0,0,0,0,0,0)
                .route(plan.seed(),a.index(),1|1<<a.index());
    }
    private static void walking()throws Exception{
        var plan=Atlas.generate(37,1);var a=plan.node(0);
        var f=frame(plan,a,OPEN,0);
        int choice=a.exits().get(1);
        var trip=VaultView.class.getDeclaredField("trip");trip.setAccessible(true);
        var mc=net.minecraft.client.Minecraft.m_91087_();
        mc.f_91074_=new net.minecraft.client.player.LocalPlayer();
        trip.set(null,new Crossing(f,new Navigation.Point(a.x()+.5,a.z()+.5),choice));
        try{
            var p=new Panel(320,240);
            AtlasHud.render(p,p.w,p.h,f);
            check(VaultView.destination()==choice&&p.keys.isEmpty(),"travel replaces choices");
            check(p.at(f,160,146)==0&&p.at(f,60,146)==-1,"stop replaces destination hitboxes");
        }finally{trip.set(null,null);mc.f_91074_=null;}
    }
    public static void main(String[] args)throws Exception{
        int masks=0,total=0;
        for(int seed=1;seed<=5;seed++)for(int tier=0;tier<Arena.TIERS;tier++){
            Atlas plan=Atlas.generate(seed,tier);
            for(var a:plan.nodes())for(int[] wh:new int[][]{{320,180},{320,240},{480,270},{720,405}}){
                var p=new Panel(wh[0],wh[1]);
                boolean last=a.role()==Branch.BOSS&&tier==Arena.TIERS-1;
                var f=frame(plan,a,last?COMPLETE:OPEN,0);
                var buttons=last?List.<Integer>of():a.exits().isEmpty()?List.of(0):a.exits();
                AtlasHud.render(p,p.w,p.h,f);
                check(p.strokes>20&&p.keys.size()==buttons.size(),"map and available choices");
                if(!a.exits().isEmpty()&&p.h>=240){
                    for(var bonus:Causeways.bonuses(plan))if(bonus.source()==a.index()){
                        String marker=bonus.x()<a.x()?p.left:p.right;
                        check(marker!=null&&marker.contains(bonus.spring()?"泉":"宝"),"side deck marker");
                    }
                }
                masks|=1<<buttons.size();
                for(int j=0;j<buttons.size();j++){
                    var key=p.keys.get(j);
                    int x=key.x+2,y=key.y+2;
                    check(key.label.equals(new String[]{"N","M",","}[j]),"shortcut order");
                    check(p.at(f,x,y)==buttons.get(j),"key hits correct destination");
                    check(p.at(f,x+12,y+12)==buttons.get(j),"reward hits same destination");
                    check(p.at(f,x-12,y)==-1,"gutter");
                    check(p.at(frame(plan,a,COMBAT,0),x,y)==-1&&p.at(frame(plan,a,READY,0),x,y)==-1,
                            "no combat or entrance input");
                    check(p.at(frame(plan,a,OPEN,42),x,y)==-1,"draft blocks route");
                    VaultView.sheet=true;
                    check(p.at(f,x,y)==-1,"stat panel blocks route");
                    VaultView.sheet=false;total++;
                }
            }
        }
        walking();
        check(masks==15,"zero, one, two and three destinations");
        System.out.println("Pass (HUD doubles): "+total+" keyed and clickable graph destinations, 4 sizes, all branch counts, reward and panel guards.");
    }
}
