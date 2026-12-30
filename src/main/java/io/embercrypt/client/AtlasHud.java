package io.embercrypt.client;

import io.embercrypt.Atlas;
import io.embercrypt.Branch;
import io.embercrypt.Causeways;
import io.embercrypt.Journey;
import io.embercrypt.Moon;
import io.embercrypt.VaultNet;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.CollectionBook.*;
import static io.embercrypt.client.VaultHud.*;
import static java.lang.Math.*;

/** One layout for both painting and hit testing. Indices always identify rooms,
 * even when two successive visits have the same combat/reward slot. */
final class AtlasHud {
    private static final String[] KEYS={"N","M",","};
    private static final int EDGE=0xff495b71,FADED=0xff5e7083,DEEP=0xff101a28;
    private static final int MAP_W=114, GAP=5;
    private AtlasHud(){}

    record Row(int x,int y,int width,int height,int count){
        int left(int i){return x+(width+GAP)*i;}
        int slot(int px,int py){
            if(py<y||py>=y+height||px<x)return -1;
            int i=(px-x)/(width+GAP);
            return i<count&&px-left(i)<width?i:-1;
        }
    }
    static Row row(int w,int h,VaultNet.Frame f){
        Atlas plan=f.atlas();
        if(plan==null||f.offer()!=0||VaultView.sheet||VaultView.guide||VaultView.book||VaultView.spellMenu
                ||w<180||h<130||f.phase()!=Journey.Phase.OPEN.ordinal()||Crossing.next(f)<0)return null;
        if(Moon.city(plan))return MoonHud.row(w,h,f);
        int n=VaultView.walking()?1:max(1,plan.node(f.node()).exits().size());
        // Leave the relic rail, the vanilla action bar and the hotbar unobstructed.
        int margin=max(32,min(50,(w-211)/2));
        int width=min(n==1?144:118,(w-2*margin-(n-1)*GAP)/n);
        int height=VaultView.walking()?24:32;
        return new Row((w-width*n-(n-1)*GAP)/2,max(44,h-79-height),width,height,n);
    }
    private static int hovered(Row r,int w,int h){
        return r==null?-1:r.slot(sx(w,VaultView.u),sy(h,VaultView.v));
    }
    static int choice(int w,int h,VaultNet.Frame f){
        if(Moon.city(f.atlas()))return MoonHud.choice(w,h,f);
        int i=hovered(row(w,h,f),w,h);
        if(i<0)return -1;
        var exits=f.atlas().node(f.node()).exits();
        return VaultView.walking()||exits.isEmpty()?0:exits.get(i);
    }

    private static String shortName(Branch b){
        return switch(b){
            case BOSS -> "首领";
            case FORGE -> "铁砧";
            case ARCHIVE -> "藏书";
            case BARGAIN -> "血祭";
            default -> b.title;
        };
    }
    private static String reward(Branch b){
        return switch(b){
            case CAMP -> "满血 药水+2";
            case HUNT -> "精英战 秘宝";
            case FORGE -> "伤害 +2";
            case SHOP -> "金币购补给";
            case STORM -> "雷印+1 强化";
            case ARCHIVE -> "强化 金币+8";
            case WELL -> "满血 法术+1";
            case BARGAIN -> "契印 -1心";
            case HALL -> "清除守卫";
            case BOSS -> "挑战首领";
        };
    }
    private static int emblem(Branch b){
        return switch(b){
            case HALL -> 0; case BOSS -> 9; case CAMP -> 1; case HUNT -> 13;
            case FORGE -> 7; case SHOP -> 22; case STORM -> 3; case ARCHIVE -> 11;
            case WELL -> 12; case BARGAIN -> 5;
        };
    }
    private static void card(GuiGraphics g,Row r,int i,Branch role,boolean hot,boolean ascend){
        int x=r.left(i),y=r.y,w=r.width;
        int hue=ascend?GOLD:role.color;
        frame(g,x,y,w,r.height,hot?0xff263a51:DEEP,hot?WHITE:hue);
        box(g,x+3,y+1,w-6,1,hue);
        box(g,x+5,y+5,12,11,0xff070f1b);
        label(g,x+8,y+7,KEYS[i],hot?WHITE:hue);
        if(w>=52)label(g,x+21,y+7,ascend?"升降台":w>=100?"前往 "+role.title:role.title,hue);
        if(w>=52&&w<76)for(int j=-2;j<=2;j++)box(g,x+w-7-abs(j),y+10+j,2,1,hue);
        if(w>=76)icon(g,ascend?10:emblem(role),x+w-20,y+3,15);
        if(w>=66)label(g,x+6,y+20,ascend?"进入下一层":w>=106?role.info:reward(role),WHITE);
        else if(w>=34)label(g,x+5,y+20,ascend?"升层":shortName(role),WHITE);
    }
    private static void stop(GuiGraphics g,Row r,boolean hot,Atlas plan,int target){
        frame(g,r.x,r.y,r.width,r.height,0xff113638,hot?WHITE:MINT);
        label(g,r.x+7,r.y+7,"N  停止前进",WHITE);
        if(r.width>=126){
            String dest=target>0&&target<plan.nodes().size()?plan.node(target).role().title:"下一层";
            label(g,r.x+r.width-42,r.y+7,dest,MINT);
        }
        box(g,r.x+4,r.y+19,r.width-8,2,0xff304757);
        box(g,r.x+4,r.y+19,(int)round((r.width-8)*VaultView.progress()),2,MINT);
    }

    // Bottom to top, preserving the generator's left/right positions. Past
    // unchosen branches are dimmed, as are unreachable rooms beyond a fork.
    private record Plot(int x,int y,int height,int rows){
        boolean horizontal(){return height<50;}
        int cx(Atlas.Node n){
            return horizontal()?x+9+(MAP_W-18)*n.row()/(rows-1):x+MAP_W/2+(int)round(n.x()*.97);
        }
        int cy(Atlas.Node n){
            return horizontal()?y+height/2+(int)round(n.x()*(height-8d)/80)
                :y+height-9-(int)round((height-18d)*n.row()/(rows-1));
        }
    }
    private static void path(GuiGraphics g,int x,int y,int u,int v,int tint,boolean highlight){
        int count=max(1,max(abs(u-x),abs(v-y)));
        for(int i=0;i<=count;i++)
            box(g,x+(u-x)*i/count,y+(v-y)*i/count,highlight?2:1,highlight?2:1,tint);
    }
    private static boolean has(int bits,int node){return (bits&(1<<node))!=0;}
    private static int ahead(Atlas plan,Atlas.Node current,int focus){
        int bits=1<<current.index();
        for(int row=current.row();row<plan.rows()-1;row++)for(var node:plan.nodes()){
            if(node.row()!=row||!has(bits,node.index()))continue;
            for(int to:node.exits())if(row!=current.row()||focus<=0||to==focus)bits|=1<<to;
        }
        return bits;
    }
    // Side decks swap places between piers. Cache their arrangement, not the
    // changing collected bits. The atlas is immutable and holds no world state.
    private static Atlas lastPlan;
    private static int springOnLeft;
    private static void sideDecks(GuiGraphics g,int x,int y,Atlas plan,VaultNet.Frame f){
        if(lastPlan!=plan){
            springOnLeft=0;
            for(var b:Causeways.bonuses(plan))
                if(b.spring()&&b.x()<plan.node(b.source()).x())springOnLeft|=1<<b.source();
            lastPlan=plan;
        }
        boolean left=has(springOnLeft,f.node());
        int spring=has(f.springs(),f.node())?FADED:MINT;
        int vault=has(f.vaults(),f.node())?FADED:GOLD;
        label(g,x+6,y,left?"← 泉":"← 宝",left?spring:vault);
        label(g,x+MAP_W-28,y,left?"宝 →":"泉 →",left?vault:spring);
    }
    private static void map(GuiGraphics g,int w,int h,VaultNet.Frame f,Row r,int focus){
        // During battle reserve this area for attack cues, resonance and aiming.
        if(f.phase()==Journey.Phase.COMBAT.ordinal()||w<270)return;
        var plan=f.atlas();var current=plan.node(f.node());
        int x=w-MAP_W-6,y=w<308?57:42;
        int bottom=(r!=null?r.left(r.count-1)+r.width:w/2+79)>x-4?(r!=null?r.y-4:h-108):h-48;
        int size=min(139,bottom-y);
        if(size<22)return;
        frame(g,x,y,MAP_W,size,INK,EDGE);
        if(size>=103){
            label(g,x+6,y+5,"本层 "+plan.nodes().size()+" 间",GOLD);
            label(g,x+79,y+5,(current.row()+1)+" / "+plan.rows(),MINT);
            box(g,x+5,y+16,MAP_W-10,1,EDGE);
            y+=18;size-=18;
        }
        var plot=new Plot(x,y,size,plan.rows());
        if(!plot.horizontal()&&r!=null&&!current.exits().isEmpty())sideDecks(g,x,y+5,plan,f);
        boolean compact=(size-18)/(plan.rows()-1)<15;
        int upcoming=ahead(plan,current,focus),seen=f.visited()|1<<f.node();
        // Batch the pixel strokes of every connection into a single managed draw.
        g.m_286007_(() -> {
            for(var a:plan.nodes())for(int id:a.exits()){
                var b=plan.node(id);
                boolean taken=has(seen,a.index())&&has(seen,id);
                boolean next=a.index()==f.node()&&has(upcoming,id);
                boolean reachable=has(upcoming,a.index())&&has(upcoming,id);
                int color=taken?MINT:next?b.role().color:reachable?0xff788aa2:0xff334354;
                int dy=compact?0:6,dx=compact?0:max(-7,min(7,(plot.cx(b)-plot.cx(a))/3));
                path(g,plot.cx(a)+dx,plot.cy(a)-dy,plot.cx(b)-dx,plot.cy(b)+dy,color,next||taken);
            }
        });
        for(var a:plan.nodes()){
            int cx=plot.cx(a),cy=plot.cy(a);
            boolean here=a.index()==f.node(),past=has(seen,a.index()),hot=a.index()==focus;
            boolean reachable=has(upcoming,a.index()),next=current.exits().contains(a.index())&&reachable;
            int tint=here?WHITE:past?MINT:reachable?a.role().color:FADED;
            int edge=hot?WHITE:here?GOLD:past||next?tint:0xff405269;
            int fill=here?0xff63471f:hot?0xff34526c:next?0xff243345:DEEP;
            if(compact){
                int radius=size<30?2:3;
                for(int dy=-radius;dy<=radius;dy++){
                    int half=radius-abs(dy);
                    box(g,cx-half,cy+dy,half*2+1,1,dy==0&&here?GOLD:tint);
                }
            }else{
                frame(g,cx-12,cy-6,24,12,fill,edge);
                label(g,cx-9,cy-4,shortName(a.role()),tint);
            }
            if(here){
                int left=cx-(compact?6:15);
                for(int i=-2;i<=2;i++)box(g,left,cy+i,3-abs(i),1,GOLD);
            }
        }
    }
    static void render(GuiGraphics g,int w,int h,VaultNet.Frame f){
        if(Moon.city(f.atlas())){MoonHud.render(g,w,h,f);return;}
        Row r=row(w,h,f);
        int i=hovered(r,w,h);
        var plan=f.atlas();var exits=plan.node(f.node()).exits();
        int focus=VaultView.walking()?VaultView.destination():i>=0&&!exits.isEmpty()?exits.get(i):-1;
        map(g,w,h,f,r,focus);
        if(r==null)return;
        if(VaultView.walking()){stop(g,r,i==0,plan,focus);return;}
        for(int j=0;j<r.count;j++){
            Branch b=exits.isEmpty()?Branch.HALL:plan.node(exits.get(j)).role();
            card(g,r,j,b,i==j,exits.isEmpty());
        }
    }
}
