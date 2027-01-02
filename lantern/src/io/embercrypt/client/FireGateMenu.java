package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.VaultNet.Frame;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;

/** In the water city, auto-explore can clear the first sluice. It cannot
 * choose the elite or the final ferry. The prompt and VaultView.visit share
 * the same destinations, backed by the server's Moon.route graph. */
final class FireGateMenu {
    private static List<Integer> cached;
    private static int seed,site,visited;
    private FireGateMenu(){}
    static boolean fourth(Frame f){
        return f!=null&&f.room()>=9&&f.room()<=11&&Moon.five(f.seed())&&f.endless()==0;
    }
    static int automatic(int next,Frame f){
        if(fourth(f)&&(f.atEntry()||next>=6||Moon.gates(f.visited())>0||Moon.cleared(f.visited(),6)))return -1;
        return next;
    }
    static boolean traversable(int seen,int via,Frame f,int target){
        return Moon.cleared(seen,via)||via==3&&Moon.gate(target)&&fourth(f)&&Moon.gates(seen)>0;
    }
    static List<Integer> options(List<Integer> previous,Frame f,int from){
        if(!fourth(f))return previous;
        if(f.offer()!=0||f.phase()!=Journey.Phase.OPEN.ordinal()||f.atEntry())return List.of();
        int seen=f.visited();
        if(cached!=null&&seed==f.seed()&&site==from&&visited==seen)return cached;
        Atlas map=f.atlas();
        if(!map.hasNode(from)||!Moon.cleared(seen,from))return List.of();
        var list=new ArrayList<Integer>(4);
        if(from==6)list.add(7);
        else if(Moon.gates(seen)>0)add(list,map,from,seen,6);
        if(Moon.gates(seen)>0)add(list,map,from,seen,3);
        // Offer the unfinished side first, plus the way back over the open bridge.
        for(int id:new int[]{2,4})if(!Moon.cleared(seen,id))add(list,map,from,seen,id);
        for(int id:new int[]{2,4})if(Moon.cleared(seen,id))add(list,map,from,seen,id);
        site=from;seed=f.seed();visited=seen;cached=List.copyOf(list);
        return cached;
    }
    private static void add(List<Integer> list,Atlas a,int from,int seen,int to){
        if(to!=from&&Harbor.canEnter(seen,to)&&!Moon.route(a,from,to,seen).isEmpty())list.add(to);
    }
    static String title(int id,int seen){
        return switch(id){
            case 7 -> "前往第五层";
            case 6 -> Moon.cleared(seen,6)?"返回传送门":"挑战精英";
            case 3 -> Moon.cleared(seen,3)?"回访集市":"前往集市";
            default -> (Moon.cleared(seen,id)?"回":"开")+(id==2?"西水闸":"东水闸");
        };
    }
    static String[] details(int id,int seen){
        int gates=Moon.gates(seen);
        if(id==7)return new String[]{"前往第五层","进入后无法返回"};
        if(id==3)return new String[]{"北市","铭刻、重铸与共鸣","靠近摊位按 J"};
        if(id==6&&Moon.cleared(seen,id))return new String[]{"王庭已清","返回传送门"};
        if(id==6&&gates==2)return new String[]{"双闸消潮","保留精英常规招式"};
        if(Moon.gate(id)){
            if(Moon.cleared(seen,id))return new String[]{"此闸已开","可原路折返"};
            if(gates==1)return new String[]{"开启第二闸","取消王庭潮汐","放弃单闸奖励"};
        }
        boolean west=(id==6?Moon.first(seen):id)==Moon.WEST;
        return new String[]{west?"王庭 · 追身涡":"王庭 · 双带潮汐",
                west?"每三招锁定脚下":"每三招从西侧扫来",
                west?"1.5 秒内离开紫圈":"走中央安全水道",
                "单闸胜利 +5 经验","精英祝福免费刷新一次"};
    }
    private static void describe(GuiGraphics g,int x,int top,int h,int id,int seen,int tone){
        var lines=new ArrayList<String>(6);
        int limit=x-15,wide=0;
        for(String part:details(id,seen)){
            int begin=0;
            for(int i=1;i<=part.length();i++){
                if(i>begin+1&&WaterHud.width(part.substring(begin,i))>limit){
                    lines.add(part.substring(begin,i-1));
                    begin=i-1;
                }
            }
            lines.add(part.substring(begin));
        }
        for(String line:lines)wide=Math.max(wide,WaterHud.width(line));
        int height=6+lines.size()*11, y=Math.max(2,Math.min(top,h-height-3));
        CollectionBook.frame(g,x-wide-11,y,wide+8,height,0xf3091725,0xff446071);
        for(int i=0;i<lines.size();i++)
            VaultHud.label(g,x-wide-7,y+4+i*11,lines.get(i),i==0?tone:0xffe4eefa);
    }
    private static final int MORE=8, MENU=9;
    private static int lastOrigin,lastRoom,lastNode,lastSeed,lastSeen;
    private static boolean expanded,flyout;
    private static List<Integer> routes;
    private static List<Integer> routes(Frame f){
        if(routes==null||f.origin()!=lastOrigin||f.seed()!=lastSeed||f.room()!=lastRoom||
           f.node()!=lastNode||f.visited()!=lastSeen){
            lastOrigin=f.origin();lastSeed=f.seed();lastRoom=f.room();
            lastNode=f.node();lastSeen=f.visited();expanded=flyout=false;
            routes=fourth(f)?options(List.of(),f,f.node()):MoonTravel.options(f,f.node());
        }
        if(!fourth(f)&&f.node()==6&&Moon.cleared(f.visited(),6)){
            if(routes.size()<2)return List.of(7);
            if(!expanded)return List.of(7,MORE);
            var out=new ArrayList<Integer>(routes.size()+1);
            out.add(7);out.add(MORE);
            for(int id:routes)if(id!=7)out.add(id);
            return out;
        }
        return routes;
    }
    /** The chart derives every destination from the same route lists as the compact HUD. */
    static List<Integer> chartRoutes(Frame f){
        if(fourth(f))return options(List.of(),f,f.node());
        var choices=new ArrayList<>(MoonTravel.options(f,f.node()));
        if(f.node()==6&&Moon.cleared(f.visited(),6)&&!choices.contains(7))choices.add(0,7);
        return choices;
    }
    static boolean chart(GuiGraphics g,int w,int h,Frame f,int mx,int my,boolean enabled){
        return LanternRoutes.show(g,w,h,f,mx,my,enabled);
    }
    private static boolean button(GuiGraphics g,int x,int top,int step,int mx,int my,String name,int tone,boolean selected){
        boolean hot=FireHud.in(mx,my,x,top,67,step-2);
        if(g!=null){
            CollectionBook.frame(g,x,top,67,step-2,hot?0xf2223949:0xd20a1c2b,hot||selected?tone:0xff446071);
            VaultHud.box(g,x+1,top+2,2,step-6,tone);
            WaterHud.center(g,x+34,top+(step-11)/2,WaterHud.fit(name,60),hot?0xffffffff:tone);
        }
        return hot;
    }
    static int show(int old,GuiGraphics g,int w,int h,Frame f,int mouseX,int mouseY){
        if(f==null||f.offer()!=0||f.endless()!=0||f.atEntry()||w<224||h<120)return old;
        if(!fourth(f)&&(!Moon.expedition(f.seed())||f.room()<0||f.room()>=9))return old;
        if(f.phase()!=Journey.Phase.OPEN.ordinal()){
            if(g!=null&&!fourth(f)&&f.node()==6&&f.phase()==Journey.Phase.COMBAT.ordinal()&&h>=140)
                button(g,w-74,h-25,20,-1,-1,"终点守卫",0xffffcf82,false);
            return old;
        }
        var list=routes(f);
        if(list.isEmpty())return old;
        int x=w-74,bottom=h-5,available=bottom-FireReport.BOTTOM-3;
        boolean compact=available<list.size()*15;
        if(compact){
            if(available<18)x-=70;
            boolean hot=button(g,x,bottom-18,18,mouseX,mouseY,flyout?"收起选路":"选路",0xff8bf4e1,false);
            // 8 and 9 are non-target return codes. WaterHud consumes the
            // click; VaultView.visit rejects them against the real graph.
            if(g==null&&hot){flyout=!flyout;return MENU;}
            if(!flyout)return old;
            if(available<18)bottom-=19;
            else x-=70;
            available=bottom-5;
        }else flyout=false;
        int step=Math.min(21,available/list.size()),y=bottom-step*list.size();
        Atlas map=f.atlas();
        for(int i=0;i<list.size();i++){
            int id=list.get(i),top=y+i*step;
            String badge=fourth(f)||id>=7?"":VoyageBar.badge(map,f.visited(),id);
            String name=fourth(f)?title(id,f.visited()):id==MORE?(expanded?"收起路线":"继续探索"):
                VoyageBar.title(map,f.visited(),id);
            int tone=id==7?0xff8bf4e1:id==6&&!Moon.cleared(f.visited(),6)||"精英".equals(badge)?0xffffb276:
                fourth(f)&&id==3||"金币".equals(badge)||"集市".equals(badge)?0xffffdf99:
                Moon.cleared(f.visited(),id)?0xffcddbe8:0xff89dffc;
            boolean hot=button(g,x,top,step,mouseX,mouseY,name,tone,id!=MORE&&id==VaultView.destination());
            if(!hot)continue;
            if(g==null){
                if(id==MORE){
                    if(!expanded&&VaultView.destination()==7)VaultView.stop();
                    expanded=!expanded;
                }else flyout=false;
                return id;
            }
            if(fourth(f))describe(g,x,top,h,id,f.visited(),tone);
            else if(id!=MORE){
                String hint=VoyageBar.tip(map,f.visited(),id);
                if(!badge.isEmpty())hint=badge+" · "+hint;
                hint=WaterHud.fit(hint,Math.min(146,x-12));
                int wide=WaterHud.width(hint)+8;
                CollectionBook.frame(g,x-wide-3,top,wide,14,0xeb081a2a,0xff446071);
                VaultHud.label(g,x-wide+1,top+3,hint,tone);
            }
        }
        return old;
    }

    /** Reuse the same route graph and local expand state. Reserve the full right
     * column for the ledger on compact screens, with an inward-opening list. */
    static boolean lantern(GuiGraphics g,int w,int h,Frame f,int mx,int my,int right,int bottom,int boundary){
        if(f.endless()!=0||f.atEntry()||f.phase()!=Journey.Phase.OPEN.ordinal()||HarborUI.pauseRoutes())return false;
        boolean city=fourth(f);
        if(!city&&(!Moon.expedition(f.seed())||f.room()<0||f.room()>=9))return false;
        var list=routes(f);
        if(list.isEmpty())return false;
        int wide=69,step=20,x=right-wide;
        if(bottom-boundary<list.size()*step){
            if(bottom-boundary<step)x=right-84-6-wide;
            int barY=bottom-step;
            boolean hot=LanternUI.button(g,x,barY,wide,18,flyout?"收起选路":"选路",LanternUI.JADE,mx,my,true);
            if(g==null&&hot){flyout=!flyout;return true;}
            if(!flyout)return false;
            x=right-84-6-wide;
            bottom-=step;
            step=Math.min(step,(bottom-6)/list.size());
        }else flyout=false;
        int top=bottom-step*list.size();
        // A long list may reach the top bar. Park it between the floor badge and the auto switch.
        if(top<LanternUI.pad(w,h)+22)x=Math.min(x,right-115-wide);
        for(int i=0;i<list.size();i++){
            int id=list.get(i),y=top+i*step;
            String label=city?title(id,f.visited()):id==MORE?(expanded?"收起路线":"继续探索"):
                VoyageBar.title(f.atlas(),f.visited(),id);
            int tone=id==7||id==VaultView.destination()?LanternUI.JADE:
                id==6&&!Moon.cleared(f.visited(),id)?LanternUI.RED:LanternUI.WOOD;
            boolean over=LanternUI.button(g,x,y,wide,step-2,label,tone,mx,my,true);
            if(!over)continue;
            if(g==null){
                if(id==MORE){
                    if(!expanded&&VaultView.destination()==7)VaultView.stop();
                    expanded=!expanded;
                }else{
                    flyout=false;
                    VaultView.visit(f,id);
                }
                return true;
            }
            if(city)describe(g,x,y,h,id,f.visited(),LanternUI.AMBER);
            else if(id!=MORE){
                var map=f.atlas();
                String badge=VoyageBar.badge(map,f.visited(),id);
                String tip=(badge.isEmpty()?"":badge+" · ")+VoyageBar.tip(map,f.visited(),id);
                int span=Math.min(Math.min(144,x-12),WaterHud.width(tip)+10);
                LanternUI.panel(g,x-span-4,y,span,16);
                LanternUI.text(g,tip,x-span+1,y+4,span-10,LanternUI.IVORY);
            }
        }
        return false;
    }
}
