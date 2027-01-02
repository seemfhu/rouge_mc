package io.embercrypt.client;

import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.VaultHud.*;
import static io.embercrypt.client.WaterHud.*;
import static java.lang.Math.*;

/** Logical GUI pixels. No textures, font packs, or client window dimensions are required. */
final class LanternUI {
    static final int IVORY=0xfffff1cf, AMBER=0xffffd386, JADE=0xff10433e,
        WOOD=0xff3e211b, RED=0xffa8321e, TRIM=0xffcf975a, MUTED=0xffcbb39b;
    private LanternUI(){}
    static int pad(int w,int h){return min(12,min(w/48,h/27));}

    static void text(GuiGraphics g,String s,int x,int y,int maxWidth,int ink){
        draw(g,s,x,y,maxWidth,1,ink,false);
    }
    static void mid(GuiGraphics g,String s,int cx,int y,int maxWidth,int ink){
        draw(g,s,cx,y,maxWidth,1,ink,true);
    }
    static void draw(GuiGraphics g,String s,int x,int y,int span,float size,int ink,boolean centered){
        if(span<4||s.isEmpty())return;
        int pixels=width(s);
        if(pixels*0.78f>span){
            s=fit(s,(int)(span/.78f));
            pixels=width(s);
        }
        if(pixels<=0)return;
        float scale=min(size,(float)span/pixels);
        if(scale==1f){
            label(g,centered?x-pixels/2:x,y,s,ink);
            return;
        }
        var pose=g.m_280168_();
        pose.m_85836_();
        try{
            pose.m_85837_(centered?x-pixels*scale*.5:x,y+4-4*scale,0);
            pose.m_85841_(scale,scale,1);
            label(g,0,0,s,ink);
        }finally{pose.m_85849_();}
    }

    // Single-coated interiors keep the original world visible through the lacquer.
    static void panel(GuiGraphics g,int x,int y,int w,int h){
        box(g,x+3,y+1,w-6,2,0xe3321916);
        box(g,x+1,y+3,w-2,h-6,0xe3321916);
        box(g,x+3,y+h-3,w-6,2,0xe3321916);
        border(g,x,y,w,h,TRIM);
        box(g,x+4,y+1,w-8,1,0x25ffe8bd);
        box(g,x+4,y+h,w-8,1,0x740f0404);
    }
    private static void border(GuiGraphics g,int x,int y,int w,int h,int c){
        box(g,x+3,y,w-6,1,c);box(g,x+3,y+h-1,w-6,1,c);
        box(g,x,y+3,1,h-6,c);box(g,x+w-1,y+3,1,h-6,c);
        for(int d=1;d<3;d++){
            box(g,x+d,y+3-d,1,1,c);box(g,x+w-1-d,y+3-d,1,1,c);
            box(g,x+d,y+h-4+d,1,1,c);box(g,x+w-1-d,y+h-4+d,1,1,c);
        }
    }
    static boolean button(GuiGraphics g,int x,int y,int w,int h,String title,int bg,
                          int mx,int my,boolean enabled){
        boolean hot=FireHud.in(mx,my,x,y,w,h);
        if(g==null)return hot;
        int face=!enabled?0xff493830:bg, edge=enabled?hot?0xffffe8a1:TRIM:0xff886953;
        box(g,x+3,y+2,w-6,h,0x990f0302);
        box(g,x+3,y,w-6,h,face);
        box(g,x,y+3,3,h-6,face);box(g,x+w-3,y+3,3,h-6,face);
        box(g,x+3,y+1,w-6,h/2-1,0x12ffdc9b);
        box(g,x+3,y+h-5,w-6,4,0x250a0300);
        border(g,x,y,w,h,edge);
        border(g,x+2,y+2,w-4,h-4,enabled?0xb0f6c384:0x5abcd3cf);
        if(hot&&enabled)box(g,x+3,y+3,w-6,h-6,0x25ffcc73);
        draw(g,title,x+w/2,y+(h-8)/2,w-11,h>=24?1.12f:1,enabled?IVORY:MUTED,true);
        return hot;
    }
}
