package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.client.AtlasHud.Row;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.Moon.*;
import static io.embercrypt.client.CollectionBook.frame;
import static io.embercrypt.client.VaultHud.*;
import static java.lang.Math.*;

/** North-up chart of the actual docks and roads. Buttons and map dots share
 * their geometry with the click handler. No room selection packets are sent. */
final class MoonHud {
    private MoonHud(){}
    private static final int NAVY=0xfa091926,EDGE=0xff376374,WATER=0xff103345,SHADOW=0xff061722,
        FAINT=0xff71879a,ICE=0xff91daff,STAR=0xffc1a7ff,CORAL=0xffff9680;
    private static final String[] SITES={"码头","西廊","西闸","北市","东闸","东廊","王庭","升层"};
    private static final String[] KEYS={"N","M",","};

    static List<Integer> buttons(VaultNet.Frame f){
        return f.node()==BOSS?List.of(MoonTravel.LIFT):exits(f.atlas(),VaultView.localNode(f),f.visited());
    }
    private static int width(int w){return w>=368?134:w>=308?116:100;}
    static Row row(int w,int h,VaultNet.Frame f){
        int n=VaultView.walking()?1:buttons(f).size();
        if(n==0)return null;
        int left=w>=336?50:36,right=plot(w,h,f)!=null?w-width(w)-11:w-5;
        int wide=min(n==1?142:104,(right-left-(n-1)*5)/n);
        int full=wide*n+(n-1)*5;
        int high=VaultView.walking()?24:h>=162?31:19;
        int y=max(w<308?56:42,h-79-high);
        return new Row(min(right-full,(w-full)/2),y,wide,high,n);
    }
    private record Plot(int x,int y,int w,int h,int footer,int north){
        int top(){return y+17;}
        int depth(){return h-17-footer;}
        boolean small(){return depth()<59;}
        int px(double world){return x+w/2+(int)round(world*(w-34)/76);}
        int pz(double world){
            int pad=small()?6:9;
            return top()+pad+(int)round((world-north)*(depth()-2*pad-1)/71);
        }
        boolean contains(int u,int v){return u>=x&&u<x+w&&v>=y&&v<y+h;}
        int hit(Atlas plan,int u,int v){
            for(var n:plan.nodes())
                if(abs(px(n.x())-u)<=12&&abs(pz(n.z())-v)<=(small()?5:6))return n.index();
            return -1;
        }
    }
    private static Plot plot(int w,int h,VaultNet.Frame f){
        if(w<254||f==null||f.offer()!=0||!Moon.city(f.atlas())||VaultView.sheet||VaultView.guide
                ||VaultView.book||VaultView.spellMenu||f.phase()!=Journey.Phase.OPEN.ordinal())return null;
        int y=w<270?56:42;
        int height=min(172,h-y-(w>=448?47:77));
        if(height<61)return null;
        int footer=height>=112?31:height>=91?17:0;
        return new Plot(w-width(w)-6,y,width(w),height,footer,f.atlas().node(BOSS).z()-35);
    }
    static boolean contains(int w,int h,VaultNet.Frame f){
        Plot p=plot(w,h,f);
        return p!=null&&p.contains(sx(w,VaultView.u),sy(h,VaultView.v));
    }
    static int choice(int w,int h,VaultNet.Frame f){
        Row r=AtlasHud.row(w,h,f);
        if(r==null)return -1;
        int u=sx(w,VaultView.u),v=sy(h,VaultView.v);
        int i=r.slot(u,v);
        if(i>=0)return VaultView.walking()?0:buttons(f).get(i);
        Plot p=plot(w,h,f);
        if(p==null||VaultView.walking()||f.node()==BOSS)return -1;
        int id=p.hit(f.atlas(),u,v);
        return id>=0&&MoonTravel.path(f,VaultView.localNode(f),id).size()>1?id:-1;
    }
    private static int tint(int id){
        return switch(id){
            case WEST,WALK_W -> ICE;
            case EAST,WALK_E -> STAR;
            case BOSS -> CORAL;
            case MARKET,MoonTravel.LIFT -> GOLD;
            default -> MINT;
        };
    }
    private static String reward(int id,int visited,boolean shortText){
        int count=gates(visited);
        if(cleared(visited,id))return shortText?"返回":"原路返回";
        return switch(id){
            case WEST,EAST -> count>0?(shortText?"消潮":"精英 · 消潮")
                :shortText?"被动":id==WEST?"霜翼齐射":"星海落瀑";
            case WALK_W -> shortText?"西闸":"通往西闸";
            case WALK_E -> shortText?"东闸":"通往东闸";
            case MARKET -> shortText?"商店":"行商补给";
            case BOSS -> count==1?(shortText?"+12金":"胜利 +12金"):(shortText?"消潮":"潮汐已平息");
            case MoonTravel.LIFT -> "下一层";
            default -> "返回";
        };
    }
    private static void card(GuiGraphics g,Row r,int i,int id,int seen,boolean hot){
        int x=r.left(i),y=r.y(),w=r.width(),h=r.height(),hue=tint(id);
        frame(g,x,y,w,h,hot?0xff21475a:NAVY,hot?WHITE:EDGE);
        box(g,x+3,y+1,w-6,1,hue);
        box(g,x+4,y+4,10,11,SHADOW);
        label(g,x+6,y+6,KEYS[i],hue);
        String site=id==MoonTravel.LIFT?"升降台":w>=76?name(id):SITES[id];
        if(w>=38)label(g,x+17,y+6,site,hot?WHITE:hue);
        else if(w>=29)label(g,x+16,y+6,site.substring(0,1),hue);
        if(h>=28){
            String hint=reward(id,seen,w<62);
            if(w>=38||hint.length()<=2)label(g,x+5,y+18,hint,WHITE);
        }
        if(w>=87){
            int icon=switch(id){
                case WEST -> 24;case EAST -> 19;case MARKET -> 22;
                case BOSS -> 9;case MoonTravel.LIFT -> 10;default -> 29;
            };
            CollectionBook.icon(g,icon,x+w-20,y+(h-15)/2,15);
        }
    }
    private static void stop(GuiGraphics g,Row r,boolean hot){
        int x=r.x(),y=r.y(),w=r.width(),id=VaultView.destination();
        frame(g,x,y,w,r.height(),0xff10383e,hot?WHITE:MINT);
        label(g,x+7,y+7,w>=80?"N 停止前进":"N 停止",WHITE);
        if(w>=96&&id>=0&&id<SITES.length)label(g,x+w-27,y+7,SITES[id],MINT);
        box(g,x+4,y+18,w-8,2,EDGE);
        box(g,x+4,y+18,(int)round((w-8)*VaultView.progress()),2,MINT);
    }

    private static void lane(GuiGraphics g,Plot p,Atlas plan,int i,int j,int color,boolean hot,boolean closed){
        var road=way(plan,i,j);
        int u=p.px(plan.node(i).x()),v=p.pz(plan.node(i).z());
        for(int k=1;k<road.size();k++){
            int x=p.px(road.get(k).x()-.5),y=p.pz(road.get(k).z()-.5);
            int steps=max(1,max(abs(x-u),abs(y-v)));
            for(int a=0;a<steps;a++){
                if(closed&&a%4>=2)continue;
                box(g,u+(x-u)*a/steps,v+(y-v)*a/steps,hot?2:1,hot?2:1,color);
            }
            u=x;v=y;
        }
    }
    private static void water(GuiGraphics g,Plot p){
        int x=p.x,y=p.y,w=p.w;
        frame(g,x,y,w,p.h,NAVY,EDGE);
        // Crescent above the waterline, with a few short ripples on the lake.
        for(int a=-4;a<=4;a++){
            int d=abs(a)==4?1:abs(a)==3?3:4;
            box(g,x+11-d,y+8+a,1+2*d,1,GOLD);
            box(g,x+14-d,y+7+a,1+2*d,1,0xff091926);
        }
        box(g,x+6,y+14,10,1,EDGE);
        box(g,x+5,p.top()-1,w-10,1,EDGE);
        for(int i=0;i<p.depth()-2;i++){
            int k=abs(i-p.depth()/2),a=5+(int)(.7*max(0,k-p.depth()*.17));
            box(g,x+a,p.top()+i+1,w-2*a,1,k<p.depth()*.31?WATER:0xff0e293b);
            if(i%4==1){
                int dx=(i*43)%(w-2*a-11);
                box(g,x+a+dx,p.top()+i+1,4+i%7,1,0xff1d495b);
            }
        }
    }
    private static void marker(GuiGraphics g,Plot p,Atlas.Node node,int here,int focus,boolean open,int seen){
        int id=node.index(),x=p.px(node.x()),y=p.pz(node.z());
        boolean small=p.small(),done=cleared(seen,id),hot=id==focus;
        int tint=here==id?GOLD:!open?FAINT:done?MINT:tint(id);
        int r=12,h=small?5:6;
        int fill=here==id?0xff503d28:hot&&open?0xff294d63:SHADOW;
        frame(g,x-r,y-h,r*2+1,h*2+1,fill,hot?WHITE:tint);
        label(g,x-9,y-4,SITES[id],tint);
        if(id==here)for(int k=-2;k<=2;k++)box(g,x-r-4,y+k,3-abs(k),1,GOLD);
        if(done&&here!=id)box(g,x+r-2,y-h,3,3,MINT);
    }
    private static void hints(GuiGraphics g,Plot p,VaultNet.Frame f,int here,int focus,boolean open){
        if(p.footer==0)return;
        int seen=f.visited(),count=gates(seen);
        String a=count==0?"首闸 · 被动三选一":count==1?"单闸胜王 +12 金":"双闸 · 潮汐平息";
        String b=count==0?"点地图选目的地":count==1?"双闸消潮 · 无额外金":"不再获得额外金币";
        if(f.node()==BOSS){a="王庭已清 · N 升层";b="升降台在王庭北侧";}
        else if(focus==here){a="所在 · "+name(here);b="点亮起的地点寻路";}
        else if(focus==MARKET&&!open){a="开一闸可去北市";b="在廊内开 B 可续走";}
        else if(focus==BOSS&&!open){a="先开启任一水闸";b="经已开水闸入王庭";}
        else if(focus==MARKET&&count==0){a=here==WALK_W?"经西闸前往北市":"经东闸前往北市";b="B 选完被动后续走";}
        else if(focus>=0&&focus<=BOSS&&cleared(seen,focus)){
            a="返回 · "+name(focus);b="已领取的奖励不重复";
        }else if(gate(focus)&&count==0){
            Formation star=focus==WEST?Formation.WINGS:Formation.STAR;
            int rank=star.rank(f.formations());
            var major=f.skills().major();var minor=f.skills().minor();
            var partner=major!=Spec.NONE&&major.partner==star?major:
                    minor!=Spec.NONE&&minor.partner==star?minor:Spec.NONE;
            boolean align=partner!=Spec.NONE&&!partner.aligned(f.formations(),f.relics());
            var combos=Fusion.unlockedBy(star,f.formations());
            a=star.title+" · "+(rank==3?"满级":align?"契合":rank==0?"推荐":"可强化");
            b=rank==3?"改荐其他被动":!combos.isEmpty()&&combos.get(0).triple()?"可组 · "+combos.get(0).title:
                align?"激活 · "+partner.title:"首闸 · 被动三选一";
        }else if(gate(focus)){
            a="精英 · 镇闸统领";b="消潮 · 放弃额外金";
        }else if(focus==BOSS){b="全队进内圈开战";}
        else if(focus==MARKET){a="北市 · 行商补给";b="限购一件 · 可离开";}
        else if(focus==WALK_W||focus==WALK_E){
            a=focus==WALK_W?"西廊通往西水闸":"东廊通往东水闸";
            b=count==0?"廊内开 B 可点北市":"安全区可往返";
        }else if(count==0&&MoonTravel.viaGate(here)>=0){
            b=f.hunt()>=0?"点北市 · 战后续走":"开 B 可经首闸去北市";
        }else if(count==2){b=first(seen)==WEST?"西闸先开 · 免潮汐":"东闸先开 · 免潮汐";}
        int x=p.x+7,y=p.y+p.h-p.footer;
        box(g,x-2,y,p.w-10,1,EDGE);
        label(g,x,y+5,a,focus>=0&&!open&&focus!=here?DIM:GOLD);
        if(p.footer>=30)label(g,x,y+17,b,MINT);
    }
    private static void chart(GuiGraphics g,Plot p,VaultNet.Frame f,int focus){
        Atlas plan=f.atlas();
        int here=VaultView.localNode(f),seen=f.visited();
        List<Integer> trail=MoonTravel.path(f,here,focus);
        g.m_286007_(() -> {
            water(g,p);
            for(var a:plan.nodes())for(int id:a.exits()){
                if(id<a.index())continue;
                boolean closed=(id==BOSS&&!cleared(seen,a.index()))
                        ||(id==MARKET||a.index()==MARKET)&&gates(seen)==0;
                boolean done=cleared(seen,a.index())&&cleared(seen,id);
                lane(g,p,plan,a.index(),id,closed?EDGE:done?MINT:0xff7aa1b9,false,closed);
            }
            for(int i=1;i<trail.size();i++)lane(g,p,plan,trail.get(i-1),trail.get(i),GOLD,true,false);
        });
        label(g,p.x+21,p.y+5,"沉月水城",WHITE);
        label(g,p.x+p.w-36,p.y+5,"闸 "+gates(seen)+"/2",MINT);
        for(var n:plan.nodes()){
            boolean available=here!=BOSS&&(gates(seen)>0||n.index()!=BOSS&&
                    (n.index()!=MARKET||f.hunt()>=0&&MoonTravel.viaGate(here)>=0));
            marker(g,p,n,here,focus,available,seen);
        }
        hints(g,p,f,here,focus,trail.size()>1);
    }
    static void render(GuiGraphics g,int w,int h,VaultNet.Frame f){
        Row r=AtlasHud.row(w,h,f);
        if(r==null)return;
        var p=plot(w,h,f);
        int u=sx(w,VaultView.u),v=sy(h,VaultView.v),i=r.slot(u,v);
        var exits=buttons(f);
        int focus=VaultView.walking()?VaultView.destination():i>=0?exits.get(i):p==null?-1:p.hit(f.atlas(),u,v);
        if(p!=null)chart(g,p,f,focus);
        if(VaultView.walking()){stop(g,r,i==0);return;}
        for(int j=0;j<exits.size();j++)card(g,r,j,exits.get(j),f.visited(),i==j||focus==exits.get(j));
    }
}
