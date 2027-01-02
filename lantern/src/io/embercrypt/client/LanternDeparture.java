package io.embercrypt.client;

import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import io.embercrypt.*;
import io.embercrypt.VaultNet.Frame;
import static io.embercrypt.client.LanternUI.*;
import static io.embercrypt.client.VaultHud.box;
import static java.lang.Math.*;

/** Launch uses the server's Sheet. Choosing a different book still invokes
 * TacticalScreen.turn and confirm so the original item ID and nonce survive. */
final class LanternDeparture {
    private LanternDeparture(){}
    static final int INK=0xff4e2419, BROWN=0xff885337, RUST=0xff983521;
    private static final String[] SLOTS={"头","胸","腿","靴","副"};
    private static final String[] AUTO={"沿用","开启","关闭"};
    private static final WeakHashMap<TacticalScreen,Options> pages=new WeakHashMap<>();
    private static final class Options {
        int auto,w,h;
        LanternSail.Grid grid;
        boolean preferences;
    }
    private static int pending;
    private static long until;
    private static void apply(TacticalScreen s){
        if(s.groups.isEmpty())return;
        var page=pages.get(s);
        pending=page==null?0:page.auto;
        until=System.nanoTime()+30_000_000_000L;
    }
    // The actual dungeon state is authoritative. Send one ordinary B action
    // only after an explicit change and the first usable frame after entry.
    static void arrive(Frame frame,boolean inside){
        if(pending==0)return;
        if(System.nanoTime()>=until||Minecraft.m_91087_().f_91074_==null){pending=0;return;}
        if(!inside||frame==null||!LanternHud.active(frame))return;
        int desired=pending;
        pending=0;
        if((frame.hunt()>=0)!=(desired==1))VaultView.toggle();
    }

    static boolean intercept(TacticalScreen s,int key){
        if(LanternBook.intercept(s,key))return true;
        var page=pages.get(s);
        if(page==null)return false;
        if(page.preferences){
            if(key==256)page.preferences=false;
            return true;
        }
        if(key==257||key==335)apply(s);
        return false;
    }
    static boolean click(TacticalScreen s,double x,double y,int button){
        if(LanternBook.mailClick(s,x,y,button))return true;
        var page=pages.get(s);
        if(page==null||!page.preferences)return false;
        if(button==0&&LanternSettings.show(null,page.w,page.h,(int)x,(int)y,null))page.preferences=false;
        return true;
    }

    static boolean draw(TacticalScreen s,GuiGraphics g,int w,int h,int mx,int my){
        if(s.data==null)return false;
        if(LanternBook.mail(s,g,w,h,mx,my))return true;
        if(s.book){
            if(!LanternBook.draw(s,g,w,h,mx,my))return false;
        }else{
            var page=pages.computeIfAbsent(s,k->{pending=0;return new Options();});
            if(page.w!=w||page.h!=h||page.grid==null){
                page.grid=new LanternSail.Grid(w,h);
                page.w=w;page.h=h;
            }
            if(page.preferences){LanternSettings.show(g,w,h,mx,my,null);return true;}
            var grid=page.grid;
            grid.enter(g,w,h,"port");
            try{launch(s,g,grid.w,grid.h,grid.mx(mx),grid.my(my),page);}
            finally{grid.exit(g);}
        }
        if(s.hover!=null)g.m_280153_(Minecraft.m_91087_().f_91062_,s.hover,mx,my);
        return true;
    }
    static void paper(GuiGraphics g,int x,int y,int w,int h){
        panel(g,x,y,w,h);
        box(g,x+2,y+3,w-4,h-6,0xfffeeacc);
        box(g,x+4,y+1,w-8,2,0xfffff2d4);
        box(g,x+4,y+h-3,w-8,2,0xffffdda3);
        box(g,x+2,y+3,w-4,h/4,0x66fffcde);
        box(g,x+2,y+h*3/4,w-4,h-h*3/4-3,0x35ffbd56);
        box(g,x+4,y+5,1,h-10,0x449c6238);
        box(g,x+w-5,y+5,1,h-10,0x449c6238);
        for(int u:new int[]{x+4,x+w-7})for(int v:new int[]{y+4,y+h-7}){
            box(g,u,v,3,3,0xffc89250);
            box(g,u+1,v+1,1,1,0xfffff7cf);
        }
    }
    static void rule(GuiGraphics g,int x,int y,int span){
        box(g,x,y,span,1,0x58954c25);
        box(g,x+span/2-1,y-1,3,3,0xffbb7e44);
        box(g,x+span/2,y,1,1,0xffffe8a8);
    }
    private static void bind(TacticalScreen s,GuiGraphics g,int x,int y,int w,int h,String text,int color,int mx,int my,Runnable run){
        button(g,x,y,w,h,text,color,mx,my,run!=null);
        if(run!=null){
            var grid=pages.get(s).grid;
            s.hit(grid.sx(x),grid.sy(y),max(1,grid.sx(x+w)-grid.sx(x)),max(1,grid.sy(y+h)-grid.sy(y)),run);
        }
    }
    private static void badge(GuiGraphics g,String word,int x,int y,int width,int ink){
        box(g,x,y,width,13,ink);
        mid(g,word,x+width/2,y+3,width-4,IVORY);
    }
    private static void launch(TacticalScreen s,GuiGraphics g,int w,int h,int mx,int my,Options page){
        LanternArt.wash(g,"port",0,0,w,h,0x241a0b0a);
        int pad=max(4,min(20,h/18)),span=min(w-2*pad-80,min(310,max(170,(w*41)/100)));
        int high=min(h-2*pad,332),top=(h-high)/2,left=w-pad-span;
        int x=left+max(8,span/14),width=w-pad-left-2*(x-left),right=x+width;
        int foot=top+high-max(7,high/24),bh=min(26,max(16,high/11));
        boolean resume=(s.data.flags()&Tactics.RESUME)!=0,replay=s.data.mode()==Tactics.REPLAY;
        boolean ready=!s.groups.isEmpty();
        var selected=ready?s.item(s.selected):null;
        int west=left-pad*2;
        float size=min(3f,max(1.45f,h/90f));
        int title=top+high/12;
        LanternUI.draw(g,"沉月水城",pad+1,title+1,west,size,0xff471e15,false);
        LanternUI.draw(g,"沉月水城",pad,title,west,size,IVORY,false);
        int nameY=title+round(4*size)+9;
        panel(g,pad,nameY,min(west,125),18);
        mid(g,resume?"沉月水城 · 继续挑战":"五层航程 · 花港启行",pad+min(west,125)/2,nameY+5,min(west,125)-9,AMBER);
        paper(g,left,top,span,high);
        boolean small=high<192;
        int header=small?19:min(35,high/7);
        LanternUI.draw(g,replay?"再战准备":"出征准备",left+span/2,top+header/2-4,span-16,small?1.13f:1.47f,INK,true);
        rule(g,x,top+header,width);
        int rowY=top+header+5,avatar=max(28,min(width/3,high/4));
        box(g,x-1,rowY-1,avatar+2,avatar+2,TRIM);
        LanternArt.draw(g,"mage",x,rowY,avatar,avatar);
        int tx=x+avatar+6,tw=right-tx;
        LanternUI.draw(g,"火焰法师",tx,rowY+max(0,avatar/9-3),tw,small?1.02f:1.16f,INK,false);
        if(avatar>=38){
            int tagY=rowY+avatar/2-7;
            badge(g,"法术书",tx,tagY,34,JADE);
            if(ready&&tw>=62)badge(g,"已选",tx+37,tagY,24,RUST);
        }
        int choiceY=rowY+avatar-10;
        String name="暂无可选法术书";
        if(ready){
            var stack=selected.icon();
            var label=selected.loan()?null:stack.m_41786_();
            name=selected.loan()?"局内基础法术书":label==null?"随身法术书":label.getString();
            if(!selected.loan()&&FireHud.in(mx,my,tx,choiceY,tw,10))s.hover=stack;
        }
        text(g,name,tx,choiceY,tw,INK);

        int action=foot-bh,autoY=action-bh-4;
        int gearY=autoY-22,nav=rowY+avatar+4;
        int navH=min(20,gearY-nav-3);
        if(navH>=13){
            if(ready&&s.groups.get(s.selected).size()>1){
                var group=s.groups.get(s.selected);
                int arrow=24;
                bind(s,g,x,nav,arrow,navH,"◀",WOOD,mx,my,()->s.turn(s.selected,-1));
                bind(s,g,right-arrow,nav,arrow,navH,"▶",WOOD,mx,my,()->s.turn(s.selected,1));
                mid(g,"换书 "+(group.indexOf(s.index(s.selected))+1)+" / "+group.size(),x+width/2,nav+(navH-8)/2,width-arrow*2-3,INK);
            }else{
                int cell=(width-4)/2;
                bind(s,g,x,nav,cell,navH,"剑斧 · 未开放",WOOD,mx,my,null);
                bind(s,g,right-cell,nav,cell,navH,"弓 · 未开放",WOOD,mx,my,null);
            }
        }
        if(gearY-nav-navH>=16){
            int note=nav+navH+(gearY-nav-navH-8)/2;
            text(g,"随行装备",x,note,width/2,INK);
            mid(g,"进入后锁定",right-31,note,62,JADE);
        }
        int slotGap=max(19,min(28,(width-1)/5)),slotsX=x+(width-4*slotGap-18)/2;
        for(int i=0;i<5;i++)slot(s,g,s.data.gear().get(i),slotsX+i*slotGap,gearY,SLOTS[i],mx,my);
        bind(s,g,x,autoY,width,bh,"自动战斗 · "+AUTO[page.auto],page.auto==2?WOOD:JADE,mx,my,()->page.auto=(page.auto+1)%3);
        bind(s,g,x,action,width,bh,ready?(resume?"继续挑战":"确认出征"):"请先选装",RED,mx,my,ready?()->{apply(s);s.confirm();}:null);
        int compass=foot-bh,half=(west-4)/2;
        bind(s,g,pad,compass,half,bh,"界面设置",WOOD,mx,my,()->page.preferences=true);
        bind(s,g,pad+half+4,compass,half,bh,"潮汐信箱",WOOD,mx,my,()->LanternBook.openMail(s));
        int end=compass-bh-4;
        bind(s,g,pad,end,half,bh,replay?"返回结算":"返回整理",WOOD,mx,my,s::m_7379_);
        int flags=s.data.flags();
        var alerts=new java.util.ArrayList<String>();
        if((flags&Tactics.CHANGED)!=0)alerts.add("装备有变，请重新确认");
        if((flags&Tactics.NO_SPACE)!=0)alerts.add("佩戴书需留一格");
        if((flags&Tactics.LOW)!=0)alerts.add("耐久偏低");
        if((flags&Tactics.UNARMORED)!=0)alerts.add("护甲未穿齐");
        int height=end-nameY-24;
        if(!alerts.isEmpty()){
            int count=max(1,min(alerts.size(),(height-6)/11));
            int hintY=end-count*11-10;
            panel(g,pad,hintY,west,count*11+6);
            for(int n=0;n<count;n++)text(g,alerts.get(n),pad+6,hintY+4+11*n,west-12,0xffffb894);
            end=hintY;
        }
        if(ready&&end-nameY>=45){
            var stats=s.data.stats().get(s.index(s.selected));
            int statsY=end-22;
            panel(g,pad,statsY,west,18);
            mid(g,"生命 "+TacticalScreen.number(stats.life())+"   护甲 "+TacticalScreen.number(stats.armor()),pad+west/2,statsY+5,west-10,IVORY);
            end=statsY;
        }
        int n=s.data.charms().size();
        if(n>0&&end-nameY>=47){
            s.charmPage=max(1,(west-31)/20);
            if(s.charmStart>=n)s.charmStart=0;
            int py=end-26;
            for(int i=0;i<s.charmPage&&i+s.charmStart<n;i++)slot(s,g,s.data.charms().get(i+s.charmStart),pad+i*20,py,"饰",mx,my);
            if(n>s.charmPage)bind(s,g,pad+west-26,py,26,18,"▶",WOOD,mx,my,()->s.browse(1));
        }
    }
    private static void slot(TacticalScreen s,GuiGraphics g,ItemStack stack,int x,int y,String title,int mx,int my){
        boolean hot=FireHud.in(mx,my,x,y,18,18);
        box(g,x,y,18,18,hot?0xffffe8af:TRIM);
        box(g,x+1,y+1,16,16,hot?JADE:WOOD);
        if(stack.m_41619_())mid(g,title,x+9,y+5,16,MUTED);
        else{
            g.m_280480_(stack,x+1,y+1);
            if(hot)s.hover=stack;
            int cap=stack.m_41776_(),lost=stack.m_41773_();
            if(cap>0&&lost>0)box(g,x+2,y+15,max(1,round(14f*(cap-lost)/cap)),1,lost*4>cap*3?0xffff7964:0xff88dd91);
        }
    }
}
