package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Blessings.Card;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import java.util.List;
import javax.imageio.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import static io.embercrypt.Moon.*;
import static io.embercrypt.Blessings.Card.*;

/** Real WaterHud and generated block survey. Example run state, offline font and camera.
 * Run io.embercrypt.client.WaterPlate [output-directory] after compiling alongside
 * tools/BookPlate.java and tools/MoonPlate.java against build/api and build/classes. */
public final class WaterPlate extends BookPlate {
    private static final int WIDTH=480,HEIGHT=270;
    private final List<Rectangle> labels=new ArrayList<>();
    private WaterPlate(BufferedImage city)throws Exception{
        super(WIDTH,HEIGHT);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(city,0,0,WIDTH*S,HEIGHT*S,null);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        // Use the same text metrics to center the labels and to rasterize them.
        Minecraft.m_91087_().f_91062_=new net.minecraft.client.gui.Font(){
            public int m_92895_(String s){return (g.getFontMetrics().stringWidth(s)+S-1)/S;}
        };
    }
    public int m_280182_(){return WIDTH;}
    public int m_280206_(){return HEIGHT;}
    @Override public int m_280488_(net.minecraft.client.gui.Font font,String text,int x,int y,int color){
        var bounds=new Rectangle(x,y,font.m_92895_(text),9);
        if(!new Rectangle(0,0,WIDTH,HEIGHT).contains(bounds)||labels.stream().anyMatch(r->r.intersects(bounds)))
            throw new AssertionError("Clipped or overlapping HUD label: "+text);
        labels.add(bounds);
        return super.m_280488_(font,text,x,y,color);
    }
    private static void save(File file,Atlas map,BufferedImage city,boolean choosing)throws Exception{
        var canvas=new WaterPlate(city);
        int seen=0;
        for(int n:new int[]{SOUTH,WALK_W,WEST,MARKET,EAST})seen=mark(seen,n);
        int offer=choosing?10:0;
        var empty=new VaultNet.Frame(0,0,0,0,0,0,0,0,0,0,0,0,0,0,0);
        var frame=new VaultNet.Frame(map.node(EAST).room(),Journey.Phase.OPEN.ordinal(),
            0,0,0,offer,0,0,0,0,0,0,0,0,0,0,0,0,empty.stats(),empty.skills(),0,0,0)
            .route(map.seed(),EAST,seen);
        var build=Map.of(CHANCE,2,CRIT,1,POWER,1,HEART,1,HASTE,2,STAR,2,BOUNCE,1);
        var ranks=Arrays.stream(Card.values()).map(c->build.getOrDefault(c,0)).toList();
        var hand=new VaultNet.Water(0,offer,3,10,choosing,List.of(),
            choosing?List.of(ECLIPSE,POWER,BOUNCE):List.of(),ranks);
        var field=VaultNet.class.getDeclaredField("water");field.setAccessible(true);field.set(null,hand);
        VaultView.u=choosing?-166d*2/WIDTH:.53;
        VaultView.v=choosing?56d*2/HEIGHT:.30;
        VaultHud.render(canvas,frame);
        if(canvas.labels.size()<(choosing?20:8))throw new AssertionError("Water HUD was not drawn");
        canvas.g.dispose();
        var writer=ImageIO.getImageWritersByFormatName("jpg").next();
        try(var out=ImageIO.createImageOutputStream(file)){
            writer.setOutput(out);
            var options=writer.getDefaultWriteParam();
            options.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            options.setCompressionQuality(.95f);
            writer.write(null,new IIOImage(canvas.surface,null,null),options);
        }finally{writer.dispose();}
    }
    public static void main(String[] args)throws Exception{
        var dir=new File(args.length==0?"docs":args[0]);
        var map=Atlas.generate(0x82ed0418,2);
        var city=MoonPlate.survey(map,WIDTH*S*2,HEIGHT*S*2);
        Minecraft.m_91087_().f_91074_=new LocalPlayer(){
            public float m_21223_(){return 19;}
            public float m_21233_(){return 24;}
        };
        save(new File(dir,"water-run.jpg"),map,city,false);
        save(new File(dir,"water-blessing.jpg"),map,city,true);
    }
}
