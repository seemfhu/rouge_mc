package io.embercrypt.client;

import io.embercrypt.*;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.CollectionBook.frame;
import static io.embercrypt.client.CollectionBook.icon;
import static io.embercrypt.client.VaultHud.*;

/** Relic IDs precede set IDs in both the HUD rail and the collection. */
final class RelicPanel {
    private static final Relics[] ITEMS=Relics.values();
    private static final RelicSet[] SETS=RelicSet.values();
    private static final int EDGE=0xff49576b,DEEP=0xff101625,SLATE=0xff1b2637,FAINT=0xff77879b;
    private static final int LIST_Y=75,COLUMN=141,ROW=13,DETAIL=115;

    private static int setId(RelicSet set){return ITEMS.length+set.ordinal();}
    private static int activeCount(int mask){
        int count=0;
        for(var set:SETS)if(set.level(mask)>0)count++;
        return count;
    }
    private static int activeId(int mask,int index){
        for(var set:SETS)if(set.level(mask)>0&&index--==0)return setId(set);
        return -1;
    }
    private static String effect(RelicSet set,int mask){return set.level(mask)==2?set.full:set.pair;}

    // Match the badges in the rail and in the list without reusing an individual relic's icon.
    private static void badge(GuiGraphics g,RelicSet set,int x,int y){
        long bits=switch(set){
            case FORGE -> 0x08182c6e77763cL;
            case BLOOM -> 0x367f7f7f3e1c08L;
            case WIND  -> 0x06027e007f0418L;
            case STORM -> 0x0e1c383e0c1830L;
            case GOLD  -> 0x1c22495d49221cL;
        };
        for(int j=0;j<7;j++){
            int row=(int)(bits>>>(8*(6-j)))&127;
            for(int i=0;i<7;){
                if((row&(64>>i))==0){i++;continue;}
                int start=i++;
                while(i<7&&(row&(64>>i))!=0)i++;
                box(g,x+start,y+j,i-start,1,set.color);
            }
        }
    }

    // Fit two columns of relics and up to five set badges above the vanilla hotbar.
    private static int pitch(int w,int h,int mask){
        int rows=(Integer.bitCount(mask)+1)/2+(activeCount(mask)+1)/2;
        int width=Math.max(12,Math.min(20,(w-256)/4));
        return Math.max(11,Math.min(width,(h-86)/Math.max(1,rows)));
    }
    private static int badgesY(int mask,int step){return (Integer.bitCount(mask)+1)/2*step+4;}
    static int railHit(int w,int h,VaultNet.Frame f){
        int x=sx(w,VaultView.u)-6,y=sy(h,VaultView.v)-42,mask=f.relics();
        int step=pitch(w,h,mask);
        if(x<0||x>=2*step||y<0||x%step==step-1)return -1;
        int rowStart=badgesY(mask,step);
        if(y>=rowStart){
            int dy=y-rowStart;
            return dy%step==step-1?-1:activeId(mask,2*(dy/step)+x/step);
        }
        if(y%step==step-1)return -1;
        int index=2*(y/step)+x/step;
        for(var item:ITEMS)if(item.owned(mask)&&index--==0)return item.ordinal();
        return -1;
    }
    static void rail(GuiGraphics g,int w,int h,VaultNet.Frame f){
        int mask=f.relics(),step=pitch(w,h,mask),hot=railHit(w,h,f),index=0;
        for(var item:ITEMS)if(item.owned(mask)){
            int x=6+index%2*step,y=42+index/2*step;
            index++;
            var set=RelicSet.of(item);
            boolean focus=item.ordinal()==hot,active=set.level(mask)>0;
            frame(g,x,y,step-1,step-1,focus?0xff3b4151:DEEP,focus?WHITE:active?set.color:EDGE);
            icon(g,item.ordinal(),x+2,y+2,step-5);
        }
        int top=42+badgesY(mask,step);
        index=0;
        for(var set:SETS)if(set.level(mask)>0){
            if(index==0)box(g,7,top-3,2*step-3,1,EDGE);
            int x=6+index%2*step,y=top+index/2*step;
            index++;
            boolean focus=setId(set)==hot;
            frame(g,x,y,step-1,step-1,focus?0xff3b4151:SLATE,focus?WHITE:set.color);
            badge(g,set,x+(step-8)/2,y+(step-8)/2);
            if(set.level(mask)==2)box(g,x+step/2-3,y+step-2,5,1,GOLD);
        }
        if(hot<0||f.offer()!=0)return;
        int x=10+2*step,y=Math.max(41,Math.min(h-72,sy(h,VaultView.v)-12));
        if(Crossing.next(f)>=0&&y+30>h-114&&y<h-76)y=Math.max(41,h-144);
        if(f.phase()==1&&w<394)y=Math.max(61,y); // Leave compact boss warnings visible.
        if(hot<ITEMS.length){
            var item=ITEMS[hot];
            frame(g,x,y,124,30,DEEP,item.color);
            label(g,x+6,y+5,item.name+"  ·  查看",item.color);
            label(g,x+6,y+17,item.detail,WHITE);
        }else{
            var set=SETS[hot-ITEMS.length];
            frame(g,x,y,124,30,DEEP,set.color);
            label(g,x+6,y+5,set.title+"  ·  "+set.count(mask)+" 件",set.color);
            label(g,x+6,y+17,effect(set,mask),WHITE);
        }
    }

    static int hover(int dx,int dy,int mask){
        if(dx<0||dy<0)return -1;
        if(dx<105&&dy<63&&dx%21<19&&dy%21<19)return dy/21*5+dx/21;
        int y=dy-LIST_Y;
        if(y<0||y>=3*ROW||y%ROW>=12||dx>=2*COLUMN||dx%COLUMN>=138)return -1;
        return activeId(mask,(y/ROW)*2+dx/COLUMN);
    }
    static int setLink(int dx,int dy,int id){
        int x=dx-DETAIL;
        if(id<0||x<0||x>=164||dy<43||dy>=61)return -1;
        if(id<ITEMS.length)return setId(RelicSet.of(ITEMS[id]));
        if(id>=ITEMS.length+SETS.length||x%55>=53)return -1;
        return SETS[id-ITEMS.length].pieces.get(x/55).ordinal();
    }
    private static void itemDetails(GuiGraphics g,int x,int y,Relics item,int mask){
        var set=RelicSet.of(item);
        icon(g,item.ordinal(),x,y,16);
        label(g,x+20,y+4,item.name,item.color);
        label(g,x+104,y+4,item.owned(mask)?"本局已装备":"尚未获得",item.owned(mask)?MINT:DIM);
        label(g,x,y+19,item.detail,WHITE);
        label(g,x,y+31,item.extra,DIM);
        frame(g,x,y+43,164,18,SLATE,set.level(mask)>0?set.color:EDGE);
        badge(g,set,x+6,y+48);
        label(g,x+18,y+48,set.title+"  "+set.count(mask)+"/3",set.color);
        label(g,x+104,y+48,"查看套装  ›",GOLD);
    }
    private static void setDetails(GuiGraphics g,int x,int y,RelicSet set,int mask){
        int level=set.level(mask),n=set.count(mask);
        badge(g,set,x,y+4);
        label(g,x+11,y+3,set.title+"  "+n+"/3",set.color);
        label(g,x+79,y+3,level>0?"已激活":"未激活",level>0?MINT:DIM);
        label(g,x+116,y+3,n<3?"缺少 "+(3-n)+" 件":"已集齐",n<3?0xffffa290:GOLD);
        label(g,x,y+17,"2 件  "+set.pair,level==1?MINT:DIM);
        label(g,x,y+30,"3 件  "+set.full,level==2?GOLD:DIM);
        for(int i=0;i<3;i++){
            var piece=set.pieces.get(i);
            int u=x+i*55;
            boolean found=piece.owned(mask);
            frame(g,u,y+43,53,18,SLATE,found?set.color:EDGE);
            label(g,u+6,y+48,piece.name,found?WHITE:0xffffa290);
        }
    }
    static void render(GuiGraphics g,int a,int b,int r,int id,VaultNet.Frame f){
        int mask=f.relics();
        if(id<0||id>=ITEMS.length+SETS.length)id=0;
        for(var item:ITEMS){
            int i=item.ordinal(),u=a+i%5*21,v=b+i/5*21;
            boolean found=item.owned(mask),selected=id==i;
            boolean member=id>=ITEMS.length&&setId(RelicSet.of(item))==id;
            frame(g,u,v,19,19,selected||member?0xff354356:SLATE,
                selected?WHITE:member?SETS[id-ITEMS.length].color:found?item.color:EDGE);
            icon(g,i,u+2,v+2,15);
            if(!found)box(g,u+1,v+1,17,17,0x980a1020);
        }
        box(g,a+108,b,1,61,EDGE);
        if(id<ITEMS.length)itemDetails(g,a+DETAIL,b,ITEMS[id],mask);
        else setDetails(g,a+DETAIL,b,SETS[id-ITEMS.length],mask);

        int count=activeCount(mask);
        label(g,a,b+64,"已激活套装  "+count+" / "+SETS.length,GOLD);
        label(g,a+103,b+64,"遗物 "+Integer.bitCount(mask)+" / "+ITEMS.length,DIM);
        label(g,a+187,b+64,"锻造 +"+f.smith()+"   法术 +"+f.magic(),DIM);
        if(count==0){
            label(g,a,b+86,"集齐同套任意两件遗物即可激活套装效果",FAINT);
            return;
        }
        int index=0;
        for(var set:SETS)if(set.level(mask)>0){
            int x=a+index%2*COLUMN,y=b+LIST_Y+index/2*ROW;
            index++;
            box(g,x,y,138,12,id==setId(set)?0xff34445d:SLATE);
            badge(g,set,x+2,y+2);
            label(g,x+12,y+2,set.title,set.color);
            label(g,x+54,y+2,effect(set,mask),set.level(mask)==2?GOLD:WHITE);
        }
    }
}
