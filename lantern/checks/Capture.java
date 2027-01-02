package io.embercrypt.client;

import io.embercrypt.FireCard;
import io.embercrypt.FireView;
import io.embercrypt.PortWire;
import io.embercrypt.Journey;
import io.embercrypt.VaultNet;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.resources.ResourceLocation;
import java.util.*;
import java.nio.file.*;
import java.io.*;
import java.lang.reflect.*;

/**
 * Captures GuiGraphics calls made by the production JAR using repository test stubs.
 * These are synthetic snapshots, with the same menu actions and atlas as the game.
 * Text follows the test font metric, substituted with an available CJK font.
 */
public class Capture extends TradeBounds {
    static final String RELICS="embercrypt:textures/gui/relics.png";
    static final String atlas;
    static final Method dialog;
    static {
        try(InputStream s=Capture.class.getResourceAsStream("/assets/embercrypt/textures/gui/relics.png")){
            atlas=Base64.getEncoder().encodeToString(Objects.requireNonNull(s).readAllBytes());
            dialog=HarborUI.class.getDeclaredMethod("dialog",GuiGraphics.class,int.class,int.class,int.class,int.class,int[].class, HarborMenu.class);
            dialog.setAccessible(true);
        }catch(Exception e){throw new ExceptionInInitializerError(e);}
    }
    String transform(){return " transform=\"translate("+at.x()+" "+at.y()+") scale("+at.sx()+" "+at.sy()+")\"";}
    final int w,h;
    final String key;
    final List<String> problems=new ArrayList<>();
    final StringBuilder body=new StringBuilder();
    final List<Ink> words=new ArrayList<>();
    int icons=0;
    record Ink(double x,double y,double width,double height,String text){
        boolean collides(Ink b){return x+width>b.x+.0001&&b.x+b.width>x+.0001&&y+height>b.y+.0001&&b.y+b.height>y+.0001;}
    }
    Capture(String key,int w,int h){
        this.w=w; this.h=h; this.key=key;
    }
    static String escape(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;");}
    static String paint(int c){
        int alpha=c>>>24;
        String rgb=String.format(Locale.ROOT,"#%06x",c&0xffffff);
        return "fill=\""+rgb+"\""+(alpha==255?"":" fill-opacity=\""+String.format(Locale.ROOT,"%.4f",alpha/255.)+"\"");
    }
    void bounds(double x,double y,double width,double height,String name){
        if(x<-.001||y<-.001||x+width>w+.001||y+height>h+.001||width<0||height<0)
            problems.add("bounds "+name+" ("+x+","+y+" "+width+"x"+height+")");
    }
    void ink(Ink raw){
        Ink a=new Ink(at.x()+raw.x*at.sx(),at.y()+raw.y*at.sy(),raw.width*at.sx(),raw.height*at.sy(),raw.text);
        bounds(a.x,a.y,a.width,a.height,a.text);
        for(var b:words)if(a.collides(b))problems.add("collision "+a.text+" and "+b.text);
        words.add(a);
    }
    @Override public int m_280182_(){return w;}
    @Override public int m_280206_(){return h;}
    @Override public void m_280509_(int x,int y,int x2,int y2,int c){
        int left=Math.min(x,x2), top=Math.min(y,y2), width=Math.abs(x-x2), height=Math.abs(y-y2);
        bounds(at.x()+left*at.sx(),at.y()+top*at.sy(),width*at.sx(),height*at.sy(),"box");
        body.append("<rect"+transform()+" x=\""+left+"\" y=\""+top+"\" width=\""+width+"\" height=\""+height+"\" "+paint(c)+"/>\n");
    }
    @Override public int m_280488_(Font font,String text,int x,int y,int color){
        if(text==null||text.isEmpty())return 0;
        int len=font.m_92895_(text);
        ink(new Ink(x,y,len,8,text));
        if((color&0xfc000000)==0)color|=0xff000000;
        body.append("<text"+transform()+" x=\""+x+"\" y=\""+(y+7.2)+"\" textLength=\""+len+"\" lengthAdjust=\"spacingAndGlyphs\" "+
            paint(color)+">"+escape(text)+"</text>\n");
        return x+len;
    }
    @Override public void m_280411_(ResourceLocation id,int x,int y,int width,int height,float u,float v,int rw,int rh,int tw,int th){
        if(id.toString().startsWith("embercrypt:textures/gui/lantern/")){
            bounds(at.x()+x*at.sx(),at.y()+y*at.sy(),width*at.sx(),height*at.sy(),id.toString());
            if(u<0||v<0||u+rw>tw||v+rh>th)throw new IllegalStateException("invalid crop "+id);
            try(var stream=Capture.class.getResourceAsStream("/assets/"+id.toString().replace(':','/'))){
                if(stream==null)throw new IllegalStateException("missing texture "+id);
                String file=Base64.getEncoder().encodeToString(stream.readAllBytes());
                body.append("<g"+transform()+"><svg x=\""+x+"\" y=\""+y+"\" width=\""+width+"\" height=\""+height+
                    "\" viewBox=\""+u+" "+v+" "+rw+" "+rh+"\" preserveAspectRatio=\"none\"><image width=\""+tw+"\" height=\""+th+
                    "\" xlink:href=\"data:image/png;base64,"+file+"\"/></svg></g>\n");
                return;
            }catch(IOException problem){throw new UncheckedIOException(problem);}
        }
        if(!id.toString().equals(RELICS)||tw!=128||th!=96||u<0||v<0||u+rw>tw||v+rh>th)
            throw new IllegalStateException("unknown texture "+id);
        ink(new Ink(x,y,width,height,"icon "+(int)(v*8/16+u/16)));
        String mask="sprite-"+key+"-"+icons;
        body.append("<defs><clipPath id=\""+mask+"\" clipPathUnits=\"userSpaceOnUse\"><rect x=\""+x+"\" y=\""+y+"\" width=\""+width+"\" height=\""+height+"\"/></clipPath></defs>\n"+
            "<g"+transform()+" clip-path=\"url(#"+mask+")\"><use transform=\"translate("+x+" "+y+") scale("+width/(double)rw+" "+height/(double)rh+") translate("+(-u)+" "+(-v)+")\" xlink:href=\"#atlas-"+key+"\"/></g>\n");
        icons++;
    }
    void write(Path out,String title) throws IOException {
        Files.createDirectories(out);
        String svg="<svg xmlns=\"http://www.w3.org/2000/svg\" xmlns:xlink=\"http://www.w3.org/1999/xlink\" width=\""+w*3+"\" height=\""+h*3+
            "\" viewBox=\"0 0 "+w+" "+h+"\" font-family=\"Noto Sans CJK SC, Microsoft YaHei, PingFang SC, sans-serif\" font-size=\"8.2\" xml:space=\"preserve\" xml:lang=\"zh-CN\">\n"+
            "<title>"+escape(title)+"</title>\n"+
            "<desc>离线绘制的模组菜单。使用示例进度和模拟字体宽度。原版图标来自模组，未渲染游戏世界。</desc>\n"+
            "<defs><image width=\"128\" height=\"96\" style=\"image-rendering:pixelated\" id=\"atlas-"+key+"\" xlink:href=\"data:image/png;base64,"+atlas+"\"/></defs>\n"+
            "<rect width=\"100%\" height=\"100%\" fill=\"#0d1a27\"/>\n"+body+"</svg>\n";
        Files.writeString(out.resolve(key+".svg"),svg);
    }
    record Scene(String key,int site,int pier,String title){}
    static final List<Scene> scenes=List.of(
        new Scene("fisherman",1,1,"渔夫"),new Scene("merchant",1,2,"流浪商人"),new Scene("cat",6,0,"橘猫"),
        new Scene("oracle",2,0,"巫女"),new Scene("offering",3,0,"供奉香火"),
        new Scene("market",40,0,"沉月集市"),new Scene("inscription",41,0,"铭刻台"),new Scene("reforge",42,0,"重铸师"),
        new Scene("resonance",43,0,"共鸣商"),new Scene("shrine",44,0,"女神像"),
        new Scene("trader",45,0,"游商"),new Scene("practice",49,0,"临水试法"));
    static void render(Scene scene,int width,int height,Path out) throws Exception {
        int[] s=PortWire.current();Arrays.fill(s,0);
        int id=scene.site;
        s[0]=1;s[1]=100;s[9]=id;s[20]=scene.pier;s[24]=5000;
        s[42]=id<40?1:id==44?5:id==40?2:4;
        if(id>=40){s[35]=id;s[39]=id+350;}
        Capture g=new Capture(scene.key,width,height);
        FireDesk.away();
        if(id>=40&&id<=44){
            var ctor=FireView.class.getDeclaredConstructor();
            ctor.setAccessible(true);
            var v=ctor.newInstance();
            v.levels=new int[FireCard.COUNT];v.hand=new int[0];v.timers=new int[8];
            v.shopping=true;v.mode=4;v.form=2;v.progress=5;v.power=1;v.coins=55;
            v.speed=1;v.pending=-1;v.crit=.16f;v.critDmg=1.5f;
            v.levels[0]=2;v.levels[4]=2;v.levels[6]=2;v.levels[7]=1;
            v.levels[9]=1;v.levels[10]=1;
            FireDesk.market(g,width,height,-1,-1,v);
        }else{
            var f=new VaultNet.Frame(0,Journey.Phase.OPEN.ordinal(),10,0,0,0,0,0,0,0,0,0,0,0,0);
            WaterHud.key(74,f);
            if(!HarborUI.modal())throw new AssertionError("prompt did not open "+scene.key);
            var menu=HarborMenu.build(s,id,55,2,0);
            // Invoke only the menu layer, so no placeholder world or live HUD is simulated.
            dialog.invoke(null,g,width,height,-1,-1,s,menu);
            WaterHud.key(74,f);
            if(HarborUI.modal())throw new AssertionError("prompt did not close "+scene.key);
        }
        if(!g.body.toString().contains(scene.title)||g.icons<1)throw new AssertionError(scene.key+" missing title/icon");
        if(out!=null)g.write(out,scene.title);
        if(!g.problems.isEmpty()){
            System.out.println(scene.key+" "+width+"x"+height+" "+g.problems);
            throw new AssertionError("capture did not fit");
        }
    }
    public static void main(String[] args)throws Exception {
        Path out=Path.of(args.length>0?args[0]:"capture");
        for(var dim:new int[][]{{480,240},{320,180},{400,180},{640,360},{480,216}}){
            System.out.println("Test "+dim[0]+"x"+dim[1]+" across "+scenes.size()+" menus.");
            for(var scene:scenes)render(scene,dim[0],dim[1],dim[0]==480&&dim[1]==240?out:null);
        }
    }
}
