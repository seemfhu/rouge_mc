package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.VaultNet.Frame;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.LanternUI.*;
import static io.embercrypt.client.VaultHud.box;
import static io.embercrypt.client.VaultHud.label;
import static io.embercrypt.client.WaterHud.center;
import static io.embercrypt.client.WaterHud.fit;
import static java.lang.Math.*;

/** Optional full route chart. Never synthesize a hop to a facility, merchant or distant ship. */
final class LanternRoutes {
    private static boolean open;
    private static int origin,room,seed,place,seen,pick;
    private LanternRoutes(){}
    static void close(){open=false;}
    static boolean visible(){return open;}
    private static boolean allowed(Frame f){
        return f!=null&&f.offer()==0&&f.phase()==Journey.Phase.OPEN.ordinal()&&!f.atEntry()&&
            f.endless()==0&&Moon.expedition(f.seed())&&f.room()>=3&&f.room()<12&&
            !HarborUI.pauseRoutes()&&!HarborUI.modal();
    }
    private static void begin(Frame f){
        VaultView.stop();
        open=true;origin=f.origin();room=f.room();seed=f.seed();place=f.node();seen=f.visited();pick=-1;
    }
    static boolean key(int key,Frame f){
        if(open){
            if(key==77||key==256||key==259)close();
            return true;
        }
        if(key==77&&allowed(f)&&LanternHud.active(f)){begin(f);return true;}
        return false;
    }
    static boolean show(GuiGraphics g,int w,int h,Frame f,int mx,int my,boolean enabled){
        if(!enabled||!allowed(f)){close();return false;}
        if(open&&(origin!=f.origin()||room!=f.room()||seed!=f.seed()||place!=f.node()||seen!=f.visited()))close();
        if(!open){
            int y=pad(w,h);
            if(button(g,w/2-29,y,58,20,"M  航图",WOOD,mx,my,true)&&g==null){begin(f);return true;}
            return false;
        }
        MarketScale.paint(g,w,h,mx,my,(canvas,width,height,x,y)->paint(canvas,width,height,x,y,f));
        return true;
    }
    private static String shortName(Frame f,int id){
        if(id==7)return f.room()>=9?"前往第五层":"前往下层";
        return VoyageBar.title(f.atlas(),f.visited(),id);
    }
    private static String note(Frame f,int id){
        if(id==7)return "前往下一层后，无法再返回。";
        if(f.room()>=9)return String.join(" · ",FireGateMenu.details(id,f.visited()));
        if(f.room()>=6)return switch(id){
            case 2->"货船缆网控场约 2 秒。";
            case 3->"生命降至 35% 时回复 25%，每人一次。";
            case 4->"海盗船牵制远程守卫约 3.25 秒。";
            case 6->"最后一艘船决定支援，逛商店不锁定航线。";
            default->VoyageBar.tip(f.atlas(),f.visited(),id);
        };
        return switch(id){
            case 2->"找巡堤工布置挡浪板，为北关首浪留出中线。";
            case 3->"清理瞭望塔后，北关不会出现橙色侧射。";
            case 4->"蓝色横浪减速，断堤还会出现回浪。";
            case 5->"点亮灯塔后，前往北侧直角弯领取刷新券。";
            case 6->"抵达北关前可先去巡堤站与瞭望塔。";
            default->VoyageBar.tip(f.atlas(),f.visited(),id);
        };
    }
    static void paint(GuiGraphics g,int w,int h,int mx,int my,Frame f){
        boolean city=f.room()>=9,fleet=f.room()>=6&&!city;
        int x=14,y=40,span=w-2*x,area=h-y-44;
        var list=FireGateMenu.chartRoutes(f);
        if(!list.contains(pick))pick=list.isEmpty()?-1:list.get(0);
        if(g!=null){
            LanternCounter.head(g,w,h,city?"battle":fleet?"ship":"port",
                city?"王庭水闸":fleet?"旗舰支援":"越过长堤",city?"第四层 · 水城":fleet?"第三层 · 船队":"第二层 · 长堤",f.coins());
        }
        if(fleet||city){
            int[] ids=city?new int[]{2,6,4}:new int[]{2,4,3};
            int wide=span/3;
            int high=area-48;
            for(int i=0;i<3;i++){
                int id=ids[i],left=x+i*wide,ww=wide-5;
                boolean active=pick==id,here=f.node()==id,valid=list.contains(id);
                if(g==null){
                    if(valid&&FireHud.in(mx,my,left,y,ww,high)){pick=id;return;}
                    continue;
                }
                if(active||here)LanternCounter.paper(g,left,y,ww,high);
                else panel(g,left,y,ww,high);
                int titleInk=active||here?LanternCounter.RUBY:AMBER;
                int ink=active||here?LanternCounter.INK:IVORY;
                center(g,left+ww/2,y+9,shortName(f,id),titleInk);
                String badge=here?"当前地点":valid?"可前往":Moon.cleared(f.visited(),id)?"已清场":"未连通";
                if(city&&Moon.gate(id)&&Moon.cleared(f.visited(),id))badge="水闸已开";
                center(g,left+ww/2,y+high-16,badge,titleInk);
                String detail=city?switch(id){
                    case 2->"开启后封印双带潮汐";
                    case 4->"开启后封印追身涡";
                    default->switch(Moon.gates(f.visited())){case 0->"任选一闸开启石桥";case 1->"单闸迎战 · 额外奖励";default->"双闸已开 · 潮汐消退";};
                }:note(f,id);
                LanternCounter.divider(g,left+9,y+23,ww-18);
                if(high>=100){
                    int mid=left+ww/2,at=y+30+(high-100)/2;
                    if(fleet){
                        int silk=switch(id){case 2->0xffc88738;case 4->0xffb83b2b;default->0xff389d96;};
                        for(int k=-2;k<=2;k++)box(g,mid-27+k*2,at+27+k,54-k*4,1,0xff7e4526);
                        box(g,mid-1,at,2,26,0xffb98250);
                        for(int tier=0;tier<3;tier++){
                            int reach=10+4*tier;
                            box(g,mid-reach,at+tier*8,2*reach,7,0xffe0ac60);
                            box(g,mid-reach+1,at+tier*8+1,2*reach-2,5,silk);
                            box(g,mid-reach+1,at+tier*8+1,2*reach-2,1,0xffffd788);
                        }
                    }else if(id==6){
                        box(g,mid-22,at+8,44,20,0xff805538);
                        for(int a=0;a<5;a++)box(g,mid-22-a*2,at+4+a,44+a*4,1,0xffcf8e41);
                        box(g,mid-8,at+13,16,15,Moon.gates(f.visited())>0?JADE:WOOD);
                        for(int x0:new int[]{mid-20,mid+15})box(g,x0,at+12,5,9,0xffffc471);
                    }else if(id==2){
                        for(int row=0;row<2;row++)
                            for(int k=-25;k<=25;k++)box(g,mid+k,at+5+row*14+(int)(3*sin(k*.14)),1,5,
                                    Moon.cleared(f.visited(),id)?0xffae965e:0xff3a9bae);
                    }else for(int rad:new int[]{7,13,19}){
                        for(int n=0;n<48;n++)box(g,mid+(int)(rad*cos(n*PI/24)),at+15+(int)(rad*.67*sin(n*PI/24)),2,2,
                                Moon.cleared(f.visited(),id)?0xffae965e:0xffaf82ce);
                    }
                }
                LanternCounter.prose(g,left+10,y+62+(high-100)/2,ww-20,high-81-(high-100)/2,detail,ink);
            }
        }else{
            int left=span/2-5;
            if(g!=null){
                panel(g,x,y,left,area-48);
                box(g,x+3,y+3,left-6,area-54,0xff144d4a);
                LanternCounter.paper(g,x+left+8,y,span-left-8,area-48);
                center(g,x+left+4+(span-left)/2,y+10,"北关航路",LanternCounter.RUBY);
                LanternCounter.divider(g,x+left+20,y+24,span-left-32);
                String[] rows={"巡堤工  ·  挡浪板留出中线","瞭望塔  ·  清理后解除侧射","灯塔  ·  信号引导领取刷新券","断堤  ·  留意回浪与减速"};
                for(int i=0;i<rows.length;i++)label(g,x+left+18,y+31+i*min(21,(area-82)/4),
                        fit(rows[i],span-left-30),i==3?LanternCounter.RUBY:LanternCounter.INK);
            }
            int[] xs={2,2,0,0,2,4,2},ys={3,2,3,2,1,1,0};
            for(int i=0;i<7;i++){
                xs[i]=x+30+xs[i]*(left-60)/4;ys[i]=y+14+ys[i]*(area-76)/3;
            }
            var map=f.atlas();
            if(g!=null)for(int i=0;i<7;i++)for(int j:map.node(i).exits())if(j>i&&j<7){
                for(int n=1;n<16;n++)box(g,xs[i]+(xs[j]-xs[i])*n/16,ys[i]+(ys[j]-ys[i])*n/16,2,1,0xffecbb72);
            }
            for(int i=0;i<7;i++){
                int leftX=xs[i]-23,row=ys[i]-8;
                boolean current=f.node()==i,available=list.contains(i);
                if(g==null){
                    if(available&&FireHud.in(mx,my,leftX,row,46,17)){pick=i;return;}
                }else{
                    box(g,leftX,row,46,17,current?RED:pick==i?0xff147568:WOOD);
                    LanternCounter.edge(g,leftX,row,46,17,current||pick==i?LanternCounter.LIGHT:TRIM);
                    center(g,xs[i],row+4,shortName(f,i),current||available?IVORY:MUTED);
                }
            }
        }
        int bar=h-82;
        if(g!=null){
            panel(g,x,bar,span,36);
            LanternCounter.prose(g,x+9,bar+7,span-18,23,pick<0?"目前没有可前往的地点。":
                shortName(f,pick)+"  ·  "+note(f,pick),IVORY);
        }
        if(LanternCounter.button(g,x,h-38,56,24,"返回",WOOD,mx,my,true)){close();return;}
        int slots=span-154;
        for(int i=0;i<list.size();i++){
            int route=list.get(i),u=x+60+slots*i/list.size(),ww=slots/list.size()-3;
            if(LanternCounter.button(g,u,h-38,ww,24,shortName(f,route),pick==route?JADE:WOOD,mx,my,true)){
                pick=route;return;
            }
        }
        if(LanternCounter.button(g,w-x-92,h-38,92,24,pick>=0?"确认前往":"暂无航路",RED,mx,my,pick>=0)&&list.contains(pick)){
            close();VaultView.visit(f,pick);
        }
    }
}
