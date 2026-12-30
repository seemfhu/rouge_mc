package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Blessings.Card;
import io.embercrypt.VaultNet.Frame;
import io.embercrypt.VaultNet.Water;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.CollectionBook.*;
import static io.embercrypt.client.VaultHud.*;
import static java.lang.Math.*;

/** The water campaign has just two input states: walking and choosing.
 * Draw and hit-test in the same scaled coordinates, including the last, partial page. */
final class WaterHud {
    private static final int DEEP=0xff0c1a29,EDGE=0xff3e5c71,SEA=0xff163347,ICE=0xff8cd9ff;
    private static final int HEIGHT=86,PREVIOUS=3,NEXT=4;
    private static final Card[] ALL=Card.values();
    private static int page,origin,offer;
    private static int pages(Water d){return max(1,(d.choices().size()+2)/3);}
    private static Water current(Frame f){
        var d=VaultNet.water();
        if(f==null||d==null||d.origin()!=f.origin()||d.offer()!=f.offer())return null;
        if(origin!=d.origin()||offer!=d.offer()){page=0;origin=d.origin();offer=d.offer();}
        page=min(page,pages(d)-1);
        return d;
    }
    private static int count(Water d){
        return d.offer()<0?min(3,d.choices().size()-3*page):d.cards().size();
    }
    private static boolean hit(int px,int py,int x,int y,int width,int height){
        return px>=x&&px<x+width&&py>=y&&py<y+height;
    }
    private record Deck(int center,int top,int pitch,int size){
        Deck(int w,int h,Water d){
            this(w/2,min(h-HEIGHT-23,h/2-HEIGHT/2+24),min(120,(w-6)/3),count(d));
        }
        int left(int i){return center-size*pitch/2+i*pitch+2;}
        int arrow(int id){return center+(id==PREVIOUS?-69:49);}
        int hover(int x,int y){
            for(int i=0;i<size;i++)if(hit(x,y,left(i),top,pitch-4,HEIGHT))return i;
            for(int id=PREVIOUS;id<=NEXT;id++)if(hit(x,y,arrow(id),top-21,20,17))return id;
            return -1;
        }
    }
    private static void select(Water d,int slot){
        if(slot==PREVIOUS||slot==NEXT){
            page=floorMod(page+(slot==NEXT?1:-1),pages(d));return;
        }
        if(slot<0||slot>=count(d))return;
        if(d.offer()<0)VaultNet.act(VaultNet.EQUIP,d.choices().get(page*3+slot).id());
        else if(d.offer()>0)VaultNet.act(slot,d.offer());
    }
    static void key(int key,Frame f){
        var d=current(f);
        if(d==null||f.phase()==Journey.Phase.COMPLETE.ordinal())return;
        if(f.offer()==0){if(key==66)VaultView.toggle();return;}
        if(key>=49&&key<=51)select(d,key-49);
        else if(key==263||key==262)select(d,key==263?PREVIOUS:NEXT);
    }
    static boolean click(int w,int h,Frame f){
        var d=current(f);
        if(d==null)return f!=null&&f.offer()!=0;
        int x=sx(w,VaultView.u),y=sy(h,VaultView.v);
        if(f.phase()==Journey.Phase.COMPLETE.ordinal())return false;
        if(f.offer()!=0){
            select(d,new Deck(w,h,d).hover(x,y));return true;
        }
        if(hit(x,y,w-74,7,67,21)){VaultView.toggle();return true;}
        return hit(x,y,7,7,146,42)||hoverBlessing(d,x,y)!=null;
    }
    private static int width(String s){return Minecraft.m_91087_().f_91062_.m_92895_(s);}
    private static String fit(String text,int limit){
        if(width(text)<=limit)return text;
        int i=0;
        while(i<text.length()){
            int end=text.offsetByCodePoints(i,1);
            if(width(text.substring(0,end)+"…")>limit)break;
            i=end;
        }
        return text.substring(0,i)+"…";
    }
    private static void center(GuiGraphics g,int cx,int y,String s,int color){
        label(g,cx-width(s)/2,y,s,color);
    }
    private static void meter(GuiGraphics g,int x,int y,int w,int h,int fill,int dark,int light){
        box(g,x,y,w,h,0xff263c50);
        box(g,x,y,fill,h,dark);
        box(g,x,y,fill,1,light);
        if(fill>1)box(g,x+fill-1,y,1,h,light);
    }
    private static void status(GuiGraphics g,Frame f,Water d){
        var p=Minecraft.m_91087_().f_91074_;
        int hp=p==null?0:(int)ceil(p.m_21223_()),cap=p==null?1:max(1,(int)ceil(p.m_21233_()));
        frame(g,7,7,146,42,DEEP,EDGE);
        box(g,12,7,61,1,MINT);
        icon(g,1,11,11,14);
        meter(g,28,15,73,6,round(73*min(1f,(float)hp/cap)),0xffdc5268,0xffffa590);
        center(g,126,14,fit(hp+"/"+cap,46),WHITE);
        label(g,13,26,"Lv."+d.level(),MINT);
        int xp=min(Blessings.GOAL,d.xp());
        for(int i=0;i<Blessings.GOAL;i++)meter(g,53+i*12,28,10,4,i<xp?10:0,0xff319fab,MINT);
        center(g,129,26,xp+"/"+Blessings.GOAL,ICE);
        label(g,13,37,"第 "+(f.room()/3+1)+"/"+Arena.TIERS+" 层",GOLD);
        center(g,81,37,Moon.name(f.node()),WHITE);
        int gates=Moon.gates(f.visited());
        label(g,109,37,"水闸 "+gates+"/2",gates==2?MINT:DIM);
    }
    private static void mode(GuiGraphics g,int w,Frame f,int x,int y){
        int a=w-74;
        boolean on=f.hunt()>=0,hot=hit(x,y,a,7,67,21);
        int hue=on?MINT:GOLD;
        frame(g,a,7,67,21,hot?SEA:DEEP,hot?WHITE:EDGE);
        box(g,a+6,14,16,7,on?0xff277e83:0xff504135);
        box(g,a+(on?15:7),15,6,5,hue);
        label(g,a+25,14,on?"自动":"手动",hue);
        frame(g,a+49,11,13,13,DEEP,EDGE);
        label(g,a+53,14,"B",WHITE);
        if(hot){
            int span=min(132,w-163);
            String hint=on?"自动寻路与攻击":span<130?"按住移动":"点击或按住移动 · 自动攻击";
            frame(g,w-7-span,31,span,19,DEEP,EDGE);
            center(g,w-7-span/2,37,fit(hint,span-8),WHITE);
        }
    }
    private static int tint(Card c){
        return c.rare()?GOLD:switch(c.group()){
            case "近战"->0xffff9c88;case "弓术"->0xffb2e194;case "奥术"->0xffc0aaff;default->ICE;
        };
    }
    private static Card hoverBlessing(Water d,int px,int py){
        int i=0;
        for(Card c:ALL)if(d.ranks().get(c.ordinal())>0){
            if(hit(px,py,7+i%7*21,52+i/7*21,19,19))return c;
            i++;
        }
        return null;
    }
    private static void blessings(GuiGraphics g,int w,Water d,int px,int py){
        var hot=hoverBlessing(d,px,py);
        int i=0;
        for(Card c:ALL){
            int rank=d.ranks().get(c.ordinal());if(rank==0)continue;
            int x=7+i%7*21,y=52+i/7*21,hue=tint(c);
            frame(g,x,y,19,19,c==hot?SEA:DEEP,c==hot?WHITE:c.rare()?GOLD:EDGE);
            icon(g,c.icon,x+2,y+1,15);
            for(int j=0;j<rank;j++)box(g,x+9-(rank*3-1)/2+j*3,y+16,2,1,hue);
            i++;
        }
        if(hot!=null){
            int rank=d.ranks().get(hot.ordinal()),a=min(w-159,px+13),b=py-8;
            frame(g,a,b,152,32,DEEP,tint(hot));
            label(g,a+7,b+6,hot.title+"  ·  "+hot.group()+"  "+rank+"/"+hot.cap,tint(hot));
            label(g,a+7,b+18,fit((hot.rare()?"":"每级 ")+hot.detail,139),WHITE);
        }
    }
    private static void tile(GuiGraphics g,int x,int y,int w,int i,int hue,boolean hot){
        frame(g,x+1,y+2,w,HEIGHT,0xb507101a,0x7307111c);
        frame(g,x,y,w,HEIGHT,hot?SEA:DEEP,hot?WHITE:EDGE);
        box(g,x+3,y+1,w-6,1,hue);
        box(g,x+3,y+2,w-6,24,(hue&0xffffff)|(hot?0x1a000000:0x0c000000));
        frame(g,x+5,y+6,13,13,DEEP,hot?WHITE:EDGE);
        label(g,x+9,y+9,""+(i+1),hot?WHITE:hue);
        box(g,x+8,y+42,w-16,1,EDGE);
        if(hot)box(g,x+6,y+HEIGHT-2,w-12,1,hue);
    }
    private static void equipment(GuiGraphics g,Loadout.Choice choice,int x,int y,int w,int i,boolean hot){
        var item=choice.icon();var weapon=choice.weapon();
        int cx=x+w/2,hue=switch(weapon){case SPELL->0xffc0aaff;case BOW->0xffb2e194;default->GOLD;};
        tile(g,x,y,w,i,hue,hot);
        var name=item.m_41619_()?null:item.m_41786_();
        if(item.m_41619_())icon(g,28,cx-9,y+6,18);
        else g.m_280480_(item,cx-8,y+6);
        center(g,cx,y+30,fit(name==null?weapon.title:name.getString(),w-10),item.m_41793_()?0xffe1b1ff:WHITE);
        String style=switch(weapon){
            case SPELL->"法师 · 奥术飞弹";case BOW->"弓术 · 自动射击";default->"近战 · "+weapon.title;
        };
        center(g,cx,y+49,fit(style,w-6),hue);
        int max=item.m_41776_();
        String detail=max>0?"耐久 "+(max-item.m_41773_())+"/"+max:weapon==Weapon.FIST?"空手出战":"本局装备";
        center(g,cx,y+65,fit(detail,w-6),DIM);
    }
    private static void blessing(GuiGraphics g,Card c,Water d,int x,int y,int w,int i,boolean hot){
        int hue=tint(c),cx=x+w/2,rank=d.ranks().get(c.ordinal()),after=rank+c.gain(rank,d.premium());
        tile(g,x,y,w,i,hue,hot);
        icon(g,c.icon,cx-11,y+4,22);
        label(g,x+w-5-width(c.group()),y+9,c.group(),hue);
        center(g,cx,y+30,c.title+"  "+(c.rare()?"进化":rank+" → "+after),hue);
        String s=c.detail;
        if(width(s)<=w-10)center(g,cx,y+55,s,WHITE);
        else{
            int split=s.indexOf(" · ");
            if(split<0&&s.contains("击触发"))split=s.indexOf("击触发")+1;
            if(split<0&&s.contains("时再"))split=s.indexOf("时再")+1;
            if(split<0)split=s.length()/2;
            center(g,cx,y+49,fit(s.substring(0,split).trim(),w-8),WHITE);
            center(g,cx,y+61,fit(s.substring(split).replace("·","").trim(),w-8),WHITE);
        }
        for(int n=0;n<c.cap;n++)
            box(g,cx-6*c.cap+12*n+1,y+75,10,3,n<rank?hue:n<after?WHITE:EDGE);
    }
    private static void deal(GuiGraphics g,int w,int h,Water d,int px,int py){
        var deck=new Deck(w,h,d);
        boolean equip=d.offer()<0;
        int hot=deck.hover(px,py),cx=w/2,y=deck.top;
        if(deck.size==0){
            frame(g,cx-105,y+10,210,46,DEEP,EDGE);
            center(g,cx,y+20,"没有可用武器",GOLD);
            center(g,cx,y+36,"腾出一格可徒手出战，或 /ember leave",WHITE);
            return;
        }
        String title=equip?"选择本局武器":d.premium()?"潮汐祝福 · 至多升两级":"选择祝福";
        if(equip&&pages(d)>1)title="武器 "+(page+1)+"/"+pages(d);
        frame(g,cx-72,y-22,144,18,DEEP,EDGE);
        center(g,cx,y-17,title,d.premium()&&!equip?GOLD:MINT);
        if(equip&&pages(d)>1)for(int id=PREVIOUS;id<=NEXT;id++){
            int a=deck.arrow(id);
            frame(g,a,y-21,20,16,hot==id?SEA:DEEP,hot==id?WHITE:EDGE);
            center(g,a+10,y-17,id==PREVIOUS?"←":"→",GOLD);
        }
        int width=deck.pitch-4;
        for(int i=0;i<deck.size;i++){
            if(equip)equipment(g,d.choices().get(page*3+i),deck.left(i),y,width,i,i==hot);
            else blessing(g,d.cards().get(i),d,deck.left(i),y,width,i,i==hot);
        }
        String hint=equip?"悬停图标查看装备详情":d.premium()?"卡片显示每级效果":"选择后继续探索";
        String keys=deck.size==1?"1":deck.size==2?"1 / 2":"1 / 2 / 3";
        String footer=keys+"  或点击选择  ·  "+hint;
        int span=width(footer)+18;
        frame(g,cx-span/2,y+HEIGHT+5,span,16,DEEP,EDGE);
        center(g,cx,y+HEIGHT+9,footer,DIM);
        if(equip&&hot>=0&&hot<deck.size&&hit(px,py,deck.left(hot)+width/2-10,y+4,20,20)){
            var stack=d.choices().get(page*3+hot).icon();
            if(!stack.m_41619_())g.m_280153_(Minecraft.m_91087_().f_91062_,stack,px,py);
        }
    }
    static void render(GuiGraphics g,int w,int h,Frame f){
        var d=current(f);
        if(d==null)return;
        int x=sx(w,VaultView.u),y=sy(h,VaultView.v);
        boolean complete=f.phase()==Journey.Phase.COMPLETE.ordinal();
        if(d.offer()!=0)box(g,0,0,w,h,0x78040d19);
        status(g,f,d);
        if(complete){
            frame(g,w/2-111,h-53,222,45,DEEP,GOLD);
            center(g,w/2,h-44,"沉月水城 · 通关",GOLD);
            center(g,w/2,h-27,"/ember leave 离开    /ember again 重开",WHITE);
        }else if(d.offer()!=0)deal(g,w,h,d,x,y);
        else mode(g,w,f,x,y);
        if(d.offer()==0)blessings(g,w,d,x,y);
    }
}
