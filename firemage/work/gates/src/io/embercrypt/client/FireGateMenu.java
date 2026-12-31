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
    static int show(int old,GuiGraphics g,int w,int h,Frame f,int mouseX,int mouseY){
        if(!fourth(f)||w<224||h<120)return old;
        var list=options(List.of(),f,f.node());
        if(list.isEmpty())return old;
        int x=w-74,y=49,step=Math.min(21,(h-y-3)/list.size());
        for(int i=0;i<list.size();i++){
            int id=list.get(i),top=y+i*step;
            boolean hot=mouseX>=x&&mouseX<x+67&&mouseY>=top&&mouseY<top+step-2;
            if(g==null){if(hot)return id;continue;}
            int tone=id==7?0xff8bf4e1:id==6&&!Moon.cleared(f.visited(),6)?0xffffb276:
                     id==3?0xffffdf99:Moon.cleared(f.visited(),id)?0xffcddbe8:0xff89dffc;
            CollectionBook.frame(g,x,top,67,step-2,hot?0xf2223949:0xd20a1c2b,hot?tone:0xff446071);
            VaultHud.box(g,x+1,top+2,2,step-6,tone);
            WaterHud.center(g,x+34,top+(step-11)/2,WaterHud.fit(title(id,f.visited()),60),hot?0xffffffff:tone);
        }
        return old;
    }
}
