package io.embercrypt.client;
import net.minecraft.client.gui.GuiGraphics;
import static io.embercrypt.client.VaultHud.box;
import static io.embercrypt.client.LanternUI.*;
import static java.lang.Math.*;

/** Shared 16:9 artboard with one inverse map for every pointer target. */
final class LanternPage {
    static final int INK=0xff4c2519, SUB=0xff77503b, LINE=0xffb97b42;
    static final int W=480,H=270;
    interface Painter {boolean draw(GuiGraphics g,int mx,int my);}
    static boolean page(GuiGraphics g,int w,int h,int mx,int my,String background,Painter draw){
        if(w<=0||h<=0)return false;
        float s=min(w/(float)W,h/(float)H);
        double dx=(w-s*W)/2,dy=(h-s*H)/2;
        int x=(int)floor((mx-dx)/s),y=(int)floor((my-dy)/s);
        if(g==null)return draw.draw(null,x,y);
        if(background!=null)LanternArt.wash(g,background,0,0,w,h,0x5f1e1011);
        else box(g,0,0,w,h,0x90180805);
        var pose=g.m_280168_();pose.m_85836_();
        try{
            pose.m_85837_(dx,dy,0);pose.m_85841_(s,s,1);
            draw.draw(g,x,y);
        }finally{pose.m_85849_();}
        return false;
    }
    static void title(GuiGraphics g,String title,String sub){
        panel(g,180,6,120,34);box(g,183,9,114,28,0xff842314);
        draw(g,title,240,12,98,1.38f,IVORY,true);
        mid(g,sub,240,26,102,AMBER);
        for(int x:new int[]{188,289}){box(g,x,20,3,5,AMBER);box(g,x-1,21,5,3,AMBER);}
    }
    static void paper(GuiGraphics g,int x,int y,int w,int h){
        panel(g,x,y,w,h);
        box(g,x+3,y+3,w-6,h-6,0xffffe8ba);
        box(g,x+4,y+4,w-8,h/3,0xffffefcd);
        box(g,x+4,y+h-24,w-8,20,0xfff9da9e);
        for(int a:new int[]{x+5,x+w-7})for(int b:new int[]{y+5,y+h-7})box(g,a,b,2,2,LINE);
    }
}
