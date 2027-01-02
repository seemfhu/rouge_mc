package io.embercrypt.client;

import io.embercrypt.Endless;
import io.embercrypt.VaultNet.Frame;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.LanternUI.*;
import static io.embercrypt.client.LanternDeparture.*;
import static io.embercrypt.client.VaultHud.box;
import static java.lang.Math.*;

/** The choice page and manifest use separate layouts. Neither creates a
 * voyage or a reward. VoyageScreen keeps the original server-side ticket. */
final class LanternSail {
    private LanternSail(){}
    /** Fit unusually small or tall GUIs without moving the click regions.
     * In ordinary 16:9 GUI sizes, a logical pixel is one GUI pixel. */
    static final class Grid {
        final int w,h;
        private final double dx,dy;
        private final float scale;
        Grid(int width,int height){
            int sw=max(1,width),sh=max(1,height);
            scale=max(min(1f,min(sw/320f,sh/180f)),min(sw/720f,sh/405f));
            w=max(320,min(794,(int)floor(sw/scale+.0001)));
            h=max(180,min(420,(int)floor(sh/scale+.0001)));
            dx=(sw-w*(double)scale)/2;
            dy=(sh-h*(double)scale)/2;
        }
        int mx(double x){return (int)floor((x-dx)/scale);}
        int my(double y){return (int)floor((y-dy)/scale);}
        int sx(int x){return (int)round(x*scale+dx);}
        int sy(int y){return (int)round(y*scale+dy);}
        void enter(GuiGraphics g,int sw,int sh,String art){
            if(dx>=1||dy>=1)LanternArt.wash(g,art,0,0,sw,sh,0x9a1c0c0f);
            var pose=g.m_280168_();
            pose.m_85836_();
            pose.m_85837_(dx,dy,0);
            pose.m_85841_(scale,scale,1);
        }
        void exit(GuiGraphics g){g.m_280168_().m_85849_();}
    }
    record Layout(int left,int top,int width,int baseline,int buttonHeight){
        int cx(){return left+width/2;}
        int pitch(){return width/2;}
        int button(int mx,int my){
            int rx=mx-left,ry=my-baseline;
            if(ry<0||ry>=buttonHeight||rx<0||rx>=pitch()*2||rx%pitch()<2||rx%pitch()>=pitch()-2)return 0;
            return 1+rx/pitch();
        }
        void actions(GuiGraphics g,int px,int py,boolean returning,boolean waiting,boolean voting){
            for(int i=0;i<2;i++){
                String label=returning?(i==0?"1  再战一局":"2  结束返航"):(i==0?"1  无尽挑战":"2  返航结算");
                int tint=i==1?RED:returning?WOOD:JADE;
                LanternUI.button(g,left+pitch()*i+2,baseline,pitch()-4,buttonHeight,label,tint,px,py,
                    !waiting&&(i!=0||!voting));
            }
        }
    }
    static Layout layout(int w,int h,boolean returning){
        int margin=min(24,max(5,h/18));
        int line=VoyageScreen.line(h);
        int height=min(29,max(17,h/10));
        if(returning){
            int span=min(w-margin-68,min(416,max(184,w*51/100)));
            return new Layout(w-margin-span,margin,span,line,height);
        }
        int top=line-min(71,max(47,h/4));
        // Keep the last battle's toggle and values unobstructed on small screens.
        int space=w-(top<153?106:0);
        int span=min(space-24,max(216,min(376,w*62/100)));
        return new Layout((space-span)/2,top,span,line,height);
    }

    static void decision(GuiGraphics g,int w,int h,int mx,int my,Frame frame,String feedback,boolean waiting,boolean voting){
        var l=layout(w,h,false);
        LanternArt.wash(g,"storm",0,0,w,h,0x491e1014);
        int title=max(13,l.top()/3),cx=l.cx();
        float size=min(2.7f,max(1.25f,h/99f));
        draw(g,"风暴平息",cx+1,title+1,l.width(),size,0xff321b16,true);
        draw(g,"风暴平息",cx,title,l.width(),size,AMBER,true);
        mid(g,"第五层 · 首领已击败",cx,title+round(size*4)+11,l.width(),IVORY);
        panel(g,l.left()-6,l.top(),l.width()+12,l.baseline()-l.top()+l.buttonHeight()+6);
        int step=(l.baseline()-l.top()-5)/3;
        int line=l.top()+4+(step-8)/2;
        draw(g,"继续守城，还是带着战利品返航？",cx,line,l.width()-8,h>=220?1.14f:1,IVORY,true);
        mid(g,feedback.isEmpty()?"无尽落败仍算通关，可领取宝匣。":feedback,cx,line+step,l.width()-8,AMBER);
        mid(g,"锁定构筑，不再获得经验、金币和精英奖励。",cx,line+step*2,l.width()-8,IVORY);
        l.actions(g,mx,my,false,waiting,voting);
        if(frame!=null)LanternReport.live(g,w,h,frame,mx,my);
    }
    static void returnHome(GuiGraphics g,int w,int h,int mx,int my,int origin,int cleared,boolean endless,String details){
        var l=layout(w,h,true);
        LanternArt.wash(g,"ship",0,0,w,h,0x3227090d);
        int pad=max(5,min(l.left()/9,28)),span=l.left()-2*pad,cx=l.left()/2;
        int top=l.top()+h/13;
        float size=min(2.6f,max(1.15f,h/108f));
        draw(g,"凯旋归航",cx+1,top+1,span,size,0xff481e13,true);
        draw(g,"凯旋归航",cx,top,span,size,IVORY,true);
        mid(g,"沉月水城 · 通关成功",cx,top+round(4*size)+11,span,IVORY);
        int high=min(96,max(47,h/4)),y=min(h-l.top()-high,l.baseline()-high);
        panel(g,pad,y,span,high);
        int side=min(high-10,max(19,span-67));
        if(side>0)LanternArt.draw(g,"box",pad+5,y+(high-side)/2,side,side);
        int bx=pad+side+8,bw=span-side-13,mid=y+high/2;
        text(g,"水城宝匣",bx,mid-high/4-4,bw,AMBER);
        draw(g,"× "+Endless.reward(cleared),bx,mid-4,bw,high<54?1.03f:1.31f,IVORY,false);
        text(g,endless?"无尽 "+cleared+" 波":"五层通关",bx,mid+high/4-4,bw,MUTED);
        if(y-top>62){
            panel(g,pad,y-19,span,16);
            mid(g,details,cx,y-15,span-6,IVORY);
        }
        mid(g,l.button(mx,my)==1?"领取后再战":"返航后领取奖励",cx,l.baseline()+l.buttonHeight()/2-4,span,IVORY);
        if(!FireReport.summary(g,origin,w,h,mx,my)){
            paper(g,l.left(),l.top(),l.width(),l.baseline()-l.top()-5);
            mid(g,"等待本局战报",l.cx(),h/2-10,l.width()-20,INK);
        }
        l.actions(g,mx,my,true,false,false);
    }
}
