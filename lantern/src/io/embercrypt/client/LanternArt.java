package io.embercrypt.client;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import static io.embercrypt.client.VaultHud.box;

/** Source art is stored once in each JAR. Let the game's texture manager own GL resources. */
final class LanternArt {
    private LanternArt(){}
    private static final Map<String,ResourceLocation> TEXTURES=new HashMap<>();
    private static ResourceLocation texture(String id){
        return TEXTURES.computeIfAbsent(id,n->new ResourceLocation("embercrypt","textures/gui/lantern/"+n+".png"));
    }
    static int width(String name){
        return switch(name){
            case "battle","book","lake","port","ship","shop","shrine","storm" -> 830;
            default -> 412;
        };
    }
    static int height(String name){return width(name)==830?464:412;}
    static void draw(GuiGraphics g,String name,int x,int y,int w,int h){
        if(g==null||w<=0||h<=0)return;
        int tw=width(name),th=height(name);
        double scale=Math.min(tw/(double)w,th/(double)h);
        int rw=Math.max(1,(int)Math.round(w*scale)),rh=Math.max(1,(int)Math.round(h*scale));
        g.m_280262_();
        g.m_280411_(texture(name),x,y,w,h,(tw-rw)*.5f,(th-rh)*.5f,rw,rh,tw,th);
    }
    static void fit(GuiGraphics g,String name,int x,int y,int w,int h){
        if(g==null||w<=0||h<=0)return;
        int tw=width(name),th=height(name);
        double scale=Math.min(w/(double)tw,h/(double)th);
        int rw=Math.max(1,(int)Math.round(tw*scale)),rh=Math.max(1,(int)Math.round(th*scale));
        g.m_280262_();
        g.m_280411_(texture(name),x+(w-rw)/2,y+(h-rh)/2,rw,rh,0,0,tw,th,tw,th);
    }
    static void wash(GuiGraphics g,String name,int x,int y,int w,int h,int argb){
        if(g==null||w<=0||h<=0)return;
        draw(g,name,x,y,w,h);
        box(g,x,y,w,h,argb);
    }
}
