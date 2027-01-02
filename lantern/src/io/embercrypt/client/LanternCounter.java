package io.embercrypt.client;

import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.VaultHud.box;
import static io.embercrypt.client.VaultHud.label;
import static io.embercrypt.client.WaterHud.width;
import static io.embercrypt.client.WaterHud.fit;
import static io.embercrypt.client.WaterHud.center;
import static io.embercrypt.client.LanternUI.*;
import static java.lang.Math.*;

/** Painted trim and typography for the quay, the shrine and the market boat. */
final class LanternCounter {
    static final int INK=0xff4b2618, OCHRE=0xff714024, RUBY=0xff972916,
            PINE=0xff135047, LIGHT=0xffffe6a3, JADE_INK=0xff8be8cf;
    private LanternCounter(){}
    static void edge(GuiGraphics g,int x,int y,int w,int h,int c){
        box(g,x+3,y,w-6,1,c);box(g,x+3,y+h-1,w-6,1,c);
        box(g,x,y+3,1,h-6,c);box(g,x+w-1,y+3,1,h-6,c);
        for(int i=1;i<=2;i++){
            box(g,x+i,y+3-i,1,1,c);box(g,x+w-1-i,y+3-i,1,1,c);
            box(g,x+i,y+h+i-4,1,1,c);box(g,x+w-1-i,y+h+i-4,1,1,c);
        }
    }
    private static void plate(GuiGraphics g,int x,int y,int w,int h,int color){
        box(g,x+3,y,w-6,h,color);
        box(g,x,y+3,3,h-6,color);box(g,x+w-3,y+3,3,h-6,color);
    }
    static void paper(GuiGraphics g,int x,int y,int w,int h){
        plate(g,x+2,y+2,w,h,0x880e0503);
        plate(g,x,y,w,h,0xffffedc7);
        for(int i=0;i<10;i++){
            int y0=y+3+(h-6)*i/10,y1=y+3+(h-6)*(i+1)/10;
            box(g,x+1,y0,w-2,y1-y0,((i*5+3)<<24)|0xeb901c);
        }
        edge(g,x,y,w,h,0xff8f4926);edge(g,x+2,y+2,w-4,h-4,0xffda9c55);
        box(g,x+6,y+3,w-12,1,0xfffff8e4);
    }
    static void divider(GuiGraphics g,int x,int y,int w){
        box(g,x,y,w,1,0xffcc955a);
        box(g,x+w/2-5,y,11,1,0xffffe9be);
        box(g,x+w/2-2,y,5,1,0xff9b5725);
        box(g,x+w/2-1,y-1,3,3,0xffbb6d32);
    }
    static void prose(GuiGraphics g,int x,int y,int w,int h,String body,int color){
        var lines=FireHud.wrap(body,w);
        int n=Math.min(lines.size(),1+Math.max(0,h-8)/10);
        int pitch=n<=1?10:Math.min(14,(h-8)/(n-1));
        for(int i=0;i<n;i++){
            String s=lines.get(i);
            if(i==n-1&&n<lines.size())s=fit(s,w-width("…"))+"…";
            label(g,x,y+i*pitch,fit(s,w),color);
        }
    }
    static void portrait(GuiGraphics g,String art,String name,int x,int y,int w,int h){
        panel(g,x,y,w,h);
        LanternArt.draw(g,art,x+3,y+3,w-6,h-6);
        edge(g,x+2,y+2,w-4,h-4,LIGHT);
        int span=min(w-8,max(62,width(name)+22));
        plaque(g,x+(w-span)/2,y+h-10,span,18,name);
    }
    static void plaque(GuiGraphics g,int x,int y,int w,int h,String title){
        plate(g,x+1,y+2,w,h,0x880e0403);plate(g,x,y,w,h,0xff881c15);
        box(g,x+2,y+2,w-4,h/2-2,0x40de6331);
        edge(g,x,y,w,h,0xffffcb74);edge(g,x+2,y+2,w-4,h-4,0xffb06530);
        int cy=y+h/2;
        for(int cx:new int[]{x+7,x+w-8}){
            box(g,cx-1,cy-1,3,3,LIGHT);box(g,cx,cy-2,1,5,LIGHT);
        }
        center(g,x+w/2,cy-4,fit(title,w-22),IVORY);
    }
    static void chip(GuiGraphics g,int x,int y,String title,int bg){
        int w=width(title)+10;
        box(g,x,y,w,14,bg);box(g,x+2,y,w-4,1,0x77ffd079);
        label(g,x+5,y+3,title,IVORY);
    }
    static void head(GuiGraphics g,int w,int h,String art,String title,String region,int coins){
        LanternArt.wash(g,art,0,0,w,h,art.equals("shop")?0x1f2a0e0d:0x590e0306);
        box(g,0,0,w,35,0x33100608);
        edge(g,1,1,w-2,h-2,0x9fdda264);
        plaque(g,w/2-73,6,146,24,title);
        int width=min((w-150)/2-20,max(72,WaterHud.width(region)+18));
        panel(g,10,9,width,18);
        center(g,10+width/2,14,fit(region,width-10),LIGHT);
        String wallet=coins>=0?coins+" 金":"行 旅";
        int walletWidth=min(104,max(62,WaterHud.width(wallet)+24)),x=w-10-walletWidth;
        panel(g,x,9,walletWidth,18);
        box(g,x+7,15,7,6,0xffffc242);box(g,x+8,14,5,8,LIGHT);
        box(g,x+10,17,2,2,0xffa7682c);
        label(g,x+18,14,fit(wallet,walletWidth-22),LIGHT);
    }
    /** Returns a press only from the null-canvas input path. */
    static boolean button(GuiGraphics g,int x,int y,int w,int h,String title,int color,int mx,int my,boolean enabled){
        return LanternUI.button(g,x,y,w,h,title,color,mx,my,enabled)&&g==null&&enabled;
    }
}
