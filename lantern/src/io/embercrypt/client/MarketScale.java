package io.embercrypt.client;

import io.embercrypt.FireView;
import net.minecraft.client.gui.GuiGraphics;

/** One viewport for artwork, pointer hover and activation, including phone GUI scales. */
final class MarketScale {
    private MarketScale() {}
    static final int MIN_W=416, MIN_H=234, MAX_W=576, MAX_H=324;
    interface Painter { void paint(GuiGraphics g, int w,int h,int px,int py); }

    static void market(GuiGraphics g,int w,int h,int px,int py,FireView v){
        paint(g,w,h,px,py,(canvas,width,height,x,y)->FireDesk.marketBase(canvas,width,height,x,y,v));
    }
    static void paint(GuiGraphics g,int w,int h,int px,int py,Painter scene){
        if(w<=0||h<=0)return;
        double scale=Math.min(Math.min(w/(double)MIN_W,h/(double)MIN_H),
                Math.max(1,Math.min(w/(double)MAX_W,h/(double)MAX_H)));
        int vw=Math.max(MIN_W,Math.min(MAX_W,(int)Math.floor(w/scale+1e-6)));
        int vh=Math.max(MIN_H,Math.min(MAX_H,(int)Math.floor(h/scale+1e-6)));
        double dx=(w-vw*scale)/2,dy=(h-vh*scale)/2;
        int mx=(int)Math.floor((px-dx)/scale+1e-8),my=(int)Math.floor((py-dy)/scale+1e-8);
        if(g==null){scene.paint(null,vw,vh,mx,my);return;}
        if(vw==w&&vh==h&&scale==1){scene.paint(g,w,h,mx,my);return;}
        var pose=g.m_280168_();
        pose.m_85836_();
        try{
            VaultHud.box(g,0,0,w,h,0xd613080c);
            pose.m_85837_(dx,dy,0);
            pose.m_85841_((float)scale,(float)scale,1);
            scene.paint(g,vw,vh,mx,my);
        }finally{pose.m_85849_();}
    }
}
