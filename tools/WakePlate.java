package io.embercrypt.client;

import io.embercrypt.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import net.minecraft.client.gui.GuiGraphics;

/** Render the real fallback reveal over a generated city for offline inspection. */
public class WakePlate extends GuiGraphics {
    static final int W=576,H=324;
    final BufferedImage frame=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
    final Graphics2D g=frame.createGraphics();
    public void m_280509_(int x,int y,int xx,int yy,int argb){
        g.setColor(new Color(argb,true));g.fillRect(x,y,xx-x,yy-y);
    }
    public static void main(String[] args)throws Exception{
        var dir=new File(args[0]);dir.mkdirs();
        var next=Atlas.generate(0x82ed0418,2);
        var city=MoonPlate.survey(next,2150,1610);
        var center=next.node(Moon.SOUTH);
        double offset=center.z()-next.node(Moon.BOSS).z()+5;
        int x=(int)(1075-16.3*Math.sin(.43)*offset);
        int y=(int)(1610*.51+16.3*Math.cos(.43)*.716*offset);
        int cw=650,ch=366;
        var sample=new WakePlate();
        var wake=FloorTide.Wake.at(null,(float)W/H);
        for(int i=0;i<=24;i++){
            sample.g.drawImage(city,0,0,W,H,x-cw/2,y-202,x+cw/2,y-202+ch,null);
            wake.paint(sample,W,H,i/24f,true);
            ImageIO.write(sample.frame,"png",new File(dir,String.format("%02d.png",i)));
        }
        sample.g.dispose();
    }
}
