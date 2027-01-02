package io.embercrypt.client;
import javax.imageio.ImageIO;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import java.awt.image.BufferedImage;
import java.util.*;
public final class Sprites extends GuiGraphics {
    static BufferedImage map;
    final Set<Integer> visible=new HashSet<>();
    int requested;
    @Override public void m_280411_(ResourceLocation id,int x,int y,int width,int height,float u,float v,int rw,int rh,int tw,int th) {
        int slot=(int)(u/16+8*v/16);
        if(slot!=requested && (requested<35||requested>39))throw new AssertionError("unexpected remap "+requested);
        for(int dx=0;dx<rw;dx++)for(int dy=0;dy<rh;dy++)if((map.getRGB((int)u+dx,(int)v+dy)>>>24)!=0)visible.add(requested);
    }
    public static void main(String...args)throws Exception{
        try(var in=Sprites.class.getResourceAsStream("/assets/embercrypt/textures/gui/relics.png")){map=ImageIO.read(in);}
        var g=new Sprites();
        for(int n=0;n<48;n++){g.requested=n;CollectionBook.icon(g,n,0,0,16);}
        for(int n=0;n<48;n++)if(!g.visible.contains(n))System.out.println("Transparent slot "+n);
        if(g.visible.size()!=Integer.parseInt(args[0]))throw new AssertionError("visible slots "+g.visible.size());
        System.out.println("PASS: "+g.visible.size()+"/48 visible icon IDs through CollectionBook.icon");
    }
}
