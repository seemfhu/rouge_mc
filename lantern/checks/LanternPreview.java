package io.embercrypt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.embercrypt.*;
import io.embercrypt.VaultNet.Frame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import javax.imageio.ImageIO;

import static io.embercrypt.FireLedger.*;

/**
 * Test-only software output of the actual WaterHud entry point. The background
 * is supplied artwork, not a capture of Minecraft. The stub font supplies the
 * advances used by the HUD. AWT supplies outlines for the print preview.
 */
public final class LanternPreview extends GuiGraphics implements AutoCloseable {
    private final int w,h;
    private final Graphics2D canvas;
    private final BufferedImage image;
    private final List<String> labels = new ArrayList<>();
    private final ArrayDeque<AffineTransform> transforms = new ArrayDeque<>();
    private final HashMap<String,BufferedImage> textures = new HashMap<>();
    private final java.awt.Font typeface = new java.awt.Font(
        System.getProperty("lantern.font","Noto Sans CJK SC"),java.awt.Font.BOLD,48);
    private final PoseStack pose = new PoseStack(){
        @Override public void m_85836_(){transforms.push(canvas.getTransform());}
        @Override public void m_85849_(){canvas.setTransform(transforms.pop());}
        @Override public void m_85837_(double x,double y,double z){canvas.translate(x,y);}
        @Override public void m_85841_(float x,float y,float z){canvas.scale(x,y);}
    };

    private LanternPreview(BufferedImage background,int w,int h){
        this.w=w;
        this.h=h;
        int scale=Math.max(1,(1440+w-1)/w);
        image=new BufferedImage(w*scale,h*scale,BufferedImage.TYPE_INT_RGB);
        canvas=image.createGraphics();
        canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        double cover=Math.max(image.getWidth()/(double)background.getWidth(),image.getHeight()/(double)background.getHeight());
        int bw=(int)Math.ceil(background.getWidth()*cover),bh=(int)Math.ceil(background.getHeight()*cover);
        canvas.drawImage(background,(image.getWidth()-bw)/2,(image.getHeight()-bh)/2,bw,bh,null);
        canvas.setClip(0,0,image.getWidth(),image.getHeight());
        canvas.scale(scale,scale);
        canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        if(typeface.canDisplayUpTo("沉月水城")!=-1)throw new IllegalStateException("Set -Dlantern.font to an installed CJK family");
    }
    @Override public void close(){canvas.dispose();}
    @Override public int m_280182_(){return w;}
    @Override public int m_280206_(){return h;}
    @Override public PoseStack m_280168_(){return pose;}
    @Override public void m_280509_(int x,int y,int x2,int y2,int color){
        canvas.setColor(new Color(color,true));
        canvas.fillRect(Math.min(x,x2),Math.min(y,y2),Math.abs(x2-x),Math.abs(y2-y));
    }
    @Override public int m_280488_(Font font,String s,int x,int y,int ink){
        labels.add(s);
        int length=font.m_92895_(s);
        if(s.isBlank())return x+length;
        AffineTransform before=canvas.getTransform();
        try {
            // Keep each glyph's advance equal to the one used during layout.
            canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            canvas.translate(x,y);
            for(int i=0;i<s.length();){
                int end=s.offsetByCodePoints(i,1);
                String ch=s.substring(i,end);
                int advance=font.m_92895_(ch);
                if(!ch.isBlank()){
                    Shape glyph=typeface.createGlyphVector(canvas.getFontRenderContext(),ch).getOutline();
                    Rectangle2D bounds=glyph.getBounds2D();
                    double ratio=Math.min(.179,(advance-.35)/Math.max(.01,bounds.getWidth()));
                    AffineTransform place=new AffineTransform();
                    place.translate(advance*.5-ratio*bounds.getCenterX(),ch.codePointAt(0)>255?7.15:7.35);
                    place.scale(ratio,ratio);
                    Shape outline=place.createTransformedShape(glyph);
                    canvas.setColor(new Color(0,0,0,Math.min(157,ink>>>24)));
                    canvas.fill(AffineTransform.getTranslateInstance(.56,.66).createTransformedShape(outline));
                    canvas.setColor(new Color(ink,true));
                    canvas.fill(outline);
                }
                canvas.translate(advance,0);
                i=end;
            }
        } finally {
            canvas.setTransform(before);
            canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_OFF);
        }
        return x+length;
    }
    private static BufferedImage load(String name){
        try(var stream=LanternPreview.class.getResourceAsStream("/assets/"+name.replace(':','/'))){
            if(stream==null)throw new IOException("Missing in mod jar: "+name);
            return ImageIO.read(stream);
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    @Override public void m_280411_(ResourceLocation id,int x,int y,int width,int height,float u,float v,int du,int dv,int tw,int th){
        var texture=textures.computeIfAbsent(id.toString(),LanternPreview::load);
        float a=(float)texture.getWidth()/tw,b=(float)texture.getHeight()/th;
        if(id.toString().contains("/lantern/"))canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        canvas.drawImage(texture,x,y,x+width,y+height,
            Math.round(a*u),Math.round(b*v),Math.round(a*(u+du)),Math.round(b*(v+dv)),null);
        canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
    }
    static void set(Class<?> owner,String name,Object value)throws Exception{
        var field=owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null,value);
    }
    static Frame scene(boolean combat)throws Exception{
        Minecraft mc=Minecraft.m_91087_();
        mc.f_91073_=new ClientLevel();
        mc.f_91074_=new LocalPlayer(){
            @Override public float m_21223_(){return 74;}
            @Override public float m_21233_(){return 92;}
        };
        var constructor=FireView.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        FireView v=constructor.newInstance();
        v.origin=42;v.token=17;v.pending=-1;v.form=2;v.coins=55;v.level=12;v.xp=4;
        v.levels=new int[FireCard.COUNT];v.timers=new int[8];v.hand=new int[0];
        v.levels[4]=2;v.levels[6]=3;v.levels[7]=2;v.levels[21]=1;v.levels[14]=1;
        v.power=1.4f;v.speed=1.1f;v.mana=126;v.max=160;v.regen=5;
        v.waiting=1;v.deferred=true;v.autoDraft=true;v.near=v.canOpen=!combat;
        set(FireView.class,"last",v);
        int phase=(combat?Journey.Phase.COMBAT:Journey.Phase.OPEN).ordinal();
        int seen=Moon.mark(Moon.mark(0,Moon.SOUTH),Moon.WALK_W);
        if(!combat)seen=Moon.mark(Moon.mark(seen,Moon.WEST),Moon.MARKET);
        Frame defaults=new Frame(9,phase,v.coins,0,0,0,0,0,0,0,0,32,v.origin,0,0);
        Frame f=new Frame(9,phase,v.coins,0,0,0,0,0,0,0,0,32,v.origin,0,0,0,0,0,
            defaults.stats(),defaults.skills(),0,0,combat?0:-1)
            .route(Moon.EXPEDITION|13,combat?Moon.WEST:Moon.MARKET,seen);
        set(VaultNet.class,"latest",f);
        set(VaultNet.class,"water",new VaultNet.Water(v.origin,0,v.xp,v.level,false,List.of(),List.of(),
            Collections.nCopies(Blessings.Card.values().length,0)));
        double[][] rows=new double[ROWS][N];
        double[] row=rows[LIVE];
        row[ACTIVE]=combat?1:0;row[FIGHT]=84*20;
        row[DMG+2]=5800;row[DMG+5]=2200;row[DMG+30+14]=1300;row[DMG+17]=700;
        set(FireLedger.class,"latest",new Book(v.origin,4,AREA+3*7+f.node(),0,rows));
        int[] port=PortWire.current();
        Arrays.fill(port,0);
        port[0]=1;port[1]=17;port[31]=2;port[32]=29;port[33]=32;
        if(!combat){port[9]=port[35]=43;port[39]=343;}
        VaultView.u=VaultView.v=0;
        return f;
    }
    @FunctionalInterface public interface Draw { void render(GuiGraphics g)throws Exception; }
    public static void shot(String dest,String key,int w,int h,Draw draw)throws Exception{
        ImageIO.setUseCache(false);
        Path out=Files.createDirectories(Path.of(dest));
        try(var screen=new LanternPreview(load("embercrypt:textures/gui/lantern/battle.png"),w,h)){
            var initial=screen.canvas.getTransform();
            draw.render(screen);
            if(!initial.equals(screen.canvas.getTransform())||!screen.transforms.isEmpty())
                throw new AssertionError("Pose leaked "+key);
            ImageIO.write(screen.image,"png",out.resolve(key+".png").toFile());
            Files.writeString(out.resolve(key+".txt"),String.join("\n",screen.labels));
        }
    }
    public static void main(String[] args)throws Exception{
        if(args.length!=2)throw new IllegalArgumentException("LanternPreview <background.jpg> <output-directory>");
        ImageIO.setUseCache(false);
        BufferedImage bg=ImageIO.read(Path.of(args[0]).toFile());
        Path out=Files.createDirectories(Path.of(args[1]));
        for(int w:new int[]{480,320,640,960})for(boolean combat:new boolean[]{true,false}){
            int h=w*9/16;
            try(var screen=new LanternPreview(bg,w,h)){
                var initial=screen.canvas.getTransform();
                WaterHud.render(screen,w,h,scene(combat));
                if(!initial.equals(screen.canvas.getTransform())||!screen.transforms.isEmpty())
                    throw new AssertionError("HUD leaked a pose");
                String key=(combat?"combat":"market")+"-"+w+"x"+h;
                System.out.println(key+" "+screen.labels);
                ImageIO.write(screen.image,"png",out.resolve(key+".png").toFile());
            }
        }
    }
}
