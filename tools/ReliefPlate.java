package io.embercrypt;

import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileOutputStream;
import java.util.*;
import javax.imageio.*;
import static java.lang.Math.*;
import static io.embercrypt.Arena.*;
import static io.embercrypt.Navigation.*;

/**
 * Offline deck atlas and isometric cutaway. All geometry comes from the generated rooms
 * and bridges. The atlas calls the movement solver for the dashed crossing examples.
 * Compile this file alongside RoutePlate and LumenPlate after tools/build.py.
 */
public final class ReliefPlate {
    private static final int PAPER=0x0b101c,INK=0xfaf4e8,GOLD=0xffc064;
    private static final int PITCH=8,W=528,H=824,HEADER=114;
    private static final Font TITLE=new Font("Noto Serif CJK SC",Font.BOLD,36);
    private static final Font TEXT=new Font("Noto Sans CJK SC",Font.PLAIN,21);
    private static final Font NUM=new Font("DejaVu Sans Mono",Font.BOLD,23);
    private static final BufferedImage[] sheets=new BufferedImage[TIERS];

    private static Graphics2D graphics(BufferedImage dst){
        var g=dst.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }
    private static void write(BufferedImage dst,String path,float quality)throws Exception{
        File file=new File(path);
        var encoder=ImageIO.getImageWritersByFormatName("jpeg").next();
        var opt=encoder.getDefaultWriteParam();
        opt.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        opt.setCompressionQuality(quality);
        try(var stream=new FileOutputStream(file);var out=ImageIO.createImageOutputStream(stream)){
            encoder.setOutput(out);
            encoder.write(null,new IIOImage(dst,null,null),opt);
        }finally{encoder.dispose();}
    }
    private static void label(Graphics2D g,Font font,int rgb,int x,int y,String s){
        g.setFont(font);g.setColor(new Color(rgb));g.drawString(s,x,y);
    }
    private static int mix(int rgb,int tint,double ratio){
        return LumenPlate.tint(rgb,tint,ratio);
    }
    private static int sheetIndex(String key){
        return key.charAt(key.indexOf('_')+1)-'0';
    }
    /** Include the service motif's own atlas, even when it differs from this tier. */
    private static int[] face(String key){
        int i=Integer.parseInt(key.substring(key.indexOf('#')+1));
        int x=(i<25?i%5:(i-25)%3)*16,y=(i<25?i/5:5+(i-25)/3)*16;
        return new int[]{x,y};
    }
    private static int deckColor(int hue,int steps){
        int low=mix(PAPER,hue,.59);
        return steps<=0?low:steps%2==1?GOLD:mix(hue,INK,min(.82,steps*.16));
    }
    private static void sample(Graphics2D g,int x,int y,int color,String name){
        g.setColor(new Color(color));g.fillRect(x,y-16,18,18);
        label(g,TEXT,INK,x+29,y,name);
    }
    private static void trail(Graphics2D g,Shape poly){
        g.setColor(new Color(12,18,36,224));g.setStroke(new BasicStroke(6f,1,1));g.draw(poly);
        g.setColor(new Color(INK));g.setStroke(new BasicStroke(2.6f,1,1,1,new float[]{4f,6f},0));g.draw(poly);
    }
    private static void gap(Graphics2D g,int x,int y){
        g.setColor(new Color(0x05080f));g.fillRect(x-11,y-11,22,22);
        g.setColor(new Color(0xff7359));g.setStroke(new BasicStroke(3,1,1));
        g.drawLine(x-5,y-5,x+5,y+5);g.drawLine(x+5,y-5,x-5,y+5);
    }
    private static int mx(int x){return W/2+x*PITCH;}
    private static int my(int z){return 418+(z+32)*PITCH;}
    private static void mapCell(Graphics2D g,Column c,int oz,int hue){
        int x=mx(c.x())-PITCH/2,y=my(c.z()-oz)-PITCH/2;
        boolean door=false,chest=false;
        for(Cell b:c.blocks()){
            if(b.y()==c.top().y()+1&&b.block().equals("purple_stained_glass"))door=true;
            if(b.block().equals("chest"))chest=true;
        }
        String block=c.top().block();
        int h=c.halfSteps();
        int fill=c.walkable()?deckColor(hue,h):mix(PAPER,hue,.22);
        if(door)fill=0xda91ff;
        if(chest)fill=0xffc56c;
        g.setColor(new Color(fill));g.fillRect(x,y,PITCH,PITCH);
        g.setColor(new Color(0x20eff3ff,true));g.fillRect(x,y,PITCH,1);
        g.setColor(new Color(0x24060b19,true));g.fillRect(x,y+PITCH-1,PITCH,1);
        if(c.walkable()&&block.startsWith("embercrypt:seal_")){
            int[] uv=face(block);
            g.drawImage(sheets[sheetIndex(block)],x,y,x+PITCH,y+PITCH,uv[0],uv[1],uv[0]+16,uv[1]+16,null);
        }
        if(c.walkable()&&h%2==1){
            g.setColor(new Color(0x88713b28,true));g.fillRect(x+1,y+3,6,2);
        }
        if(chest){
            g.setColor(new Color(0x351f20));g.fillRect(x,y+3,PITCH,2);
        }
    }
    private static void crossing(Graphics2D g,Map<Tile,Column> map,int oz,int span){
        Grid grid=t->{
            Column c=map.get(t);
            return c==null?Surface.VOID:!c.walkable()?Surface.BLOCKED:Surface.level(c.halfSteps());
        };
        int z=oz-span*GAP-16;
        for(int x:new int[]{-6,6}){
            for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)
                if(map.containsKey(new Tile(x+i,z+j)))throw new IllegalStateException("Gap filled at "+x+", "+z);
            gap(g,mx(x),my(z-oz));
        }
        int endpoint=10;
        while(endpoint<ISLE&&(map.get(new Tile(-endpoint,z))==null||map.get(new Tile(endpoint,z))==null||
                !map.get(new Tile(-endpoint,z)).walkable()||!map.get(new Tile(endpoint,z)).walkable()))endpoint++;
        if(endpoint>=ISLE)throw new IllegalStateException("No endpoints at "+z);
        var from=new Navigation.Point(.5-endpoint,z+.5);
        var to=new Navigation.Point(.5+endpoint,z+.5);
        var path=Navigation.route(from,to,grid);
        if(path.isEmpty()||!path.get(path.size()-1).tile().equals(to.tile()))
            throw new IllegalStateException("Detour not found at "+z);
        var line=new Path2D.Float();
        line.moveTo(mx(-endpoint),my(z-oz));
        for(var p:path)line.lineTo(mx(p.tile().x()),my(p.tile().z()-oz));
        trail(g,line);
        for(int sign:new int[]{-1,1}){
            int x=mx(endpoint*sign),y=my(z-oz);
            g.setColor(new Color(PAPER));g.fillOval(x-6,y-6,12,12);
            g.setColor(new Color(INK));g.fillOval(x-4,y-4,8,8);
        }
    }
    private static void atlas(String file)throws Exception{
        var page=new BufferedImage(W*4,2*H+HEADER,BufferedImage.TYPE_INT_RGB);
        var g=graphics(page);
        g.setColor(new Color(PAPER));g.fillRect(0,0,page.getWidth(),page.getHeight());
        label(g,TITLE,INK,40,66,"烬石地牢");
        label(g,TEXT,GOLD,220,64,"八层地形图");
        label(g,TEXT,0xacb7cb,408,64,"首局布局    /    下方入口，左右分路，上方首领厅");
        sample(g,1044,64,deckColor(0x91a8df,0),"低台");
        sample(g,1180,64,deckColor(0x91a8df,4),"高台");
        sample(g,1316,64,GOLD,"半阶");
        sample(g,1452,64,0xda91ff,"封印");
        gap(g,1597,56);label(g,TEXT,INK,1617,64,"断口");
        trail(g,new java.awt.geom.Line2D.Float(1735,56,1797,56));
        label(g,TEXT,INK,1814,64,"A* 断桥绕行示例");
        for(int t=0;t<TIERS;t++){
            int first=t*3,oz=center(first),hue=LumenPlate.tones[t];
            var m=(Graphics2D)g.create();
            m.translate((t%4)*W,HEADER+(t/4)*H);
            m.setClip(0,0,W,H);
            m.setPaint(new RadialGradientPaint(W/2,H/2,H*.64f,
                new float[]{0,1},new Color[]{new Color(mix(PAPER,hue,.074)),new Color(PAPER)}));
            m.fillRect(0,0,W,H);
            m.setColor(new Color(0x293142));m.fillRect(0,0,W,1);
            if(t%4!=0)m.fillRect(0,0,1,H);
            label(m,NUM,hue,34,52,"0"+(t+1));
            label(m,TITLE.deriveFont(31f),INK,88,53,theme(t));
            var map=new HashMap<Tile,Column>();
            for(int j=0;j<3;j++)for(var cols:java.util.List.of(room(first+j),bridge(first+j)))
                for(Column c:cols)map.put(new Tile(c.x(),c.z()),c);
            for(var c:map.values())mapCell(m,c,oz,hue);
            crossing(m,map,oz,0);
            crossing(m,map,oz,1);
            for(int dir:new int[]{-1,1}){
                var role=Branch.at(first+1,dir,0);
                int x=mx(ISLE*dir);
                String name=(dir<0?"左  ":"右  ")+role.title;
                label(m,TEXT,role.color,x-m.getFontMetrics(TEXT).stringWidth(name)/2,792,name);
            }
            m.dispose();
        }
        g.dispose();write(page,file,.82f);
    }

    // Reuse the same shaders and model projection as the boss studies. Reframe
    // the first three rooms and the connecting bridge as a single continuous world.
    private static void vista(String file,int t)throws Exception{
        int width=1980,height=1440,first=3*t;
        var page=new BufferedImage(width,height,BufferedImage.TYPE_INT_RGB);
        var r=new LumenPlate(t,page);
        r.cells.clear();r.filled.clear();r.lights.clear();
        var g=r.g;
        g.setTransform(new java.awt.geom.AffineTransform());g.setClip(0,0,width,height);
        g.setColor(new Color(PAPER));g.fillRect(0,0,width,height);
        r.halo(width/2,height/2,1130,r.hue,71);
        var random=new Random(713);
        for(int i=0;i<560;i++){
            g.setColor(new Color(r.hue|((14+random.nextInt(88))<<24),true));
            int size=random.nextInt(13)==0?3:1;
            g.fillRect(random.nextInt(width),random.nextInt(height),size,size);
        }
        double x0=1000,x1=-1000,y0=1000,y1=-1000;
        for(var columns:java.util.List.of(room(first),bridge(first),room(first+1))){
            for(var col:columns)for(Cell raw:col.blocks()){
                int x=raw.x(),z=raw.z()-center(first)+16,h=raw.y()-Y;
                String key=raw.block();
                Cell c=new Cell(x,h,z,key);
                r.cells.add(c);
                if(LumenPlate.light(key)>0)r.lights.add(c);
                if(!LumenPlate.translucent(key))r.filled.put(LumenPlate.key(x,h,z),key);
                // In a single scene multiple families of inlays can coexist.
                if(key.startsWith("embercrypt:seal_")&&sheetIndex(key)!=t){
                    int[] uv=face(key);
                    r.cache.put(key+"+",sheets[sheetIndex(key)].getRGB(uv[0],uv[1],16,16,null,0,16));
                }
                x0=min(x0,x-z-1);x1=max(x1,x-z+1);
                y0=min(y0,LumenPlate.slope*(x+z-1)-LumenPlate.rise*h);
                y1=max(y1,LumenPlate.slope*(x+z+1)-LumenPlate.rise*(h-1));
            }
        }
        r.cells.sort(Comparator.comparingInt(c->c.x()+c.y()+c.z()));
        r.scale=min((width-108)/(x1-x0),(height-130)/(y1-y0));
        r.ox=width*.5-r.scale*(x0+x1)*.5;
        r.oy=height*.5-r.scale*(y0+y1)*.5;
        for(var cell:r.cells)r.block(cell);
        for(var cell:r.lights){
            int x=cell.x(),z=cell.z(),h=cell.y();
            if(r.has(x,h+1,z)&&r.has(x+1,h,z)&&r.has(x,h,z+1))continue;
            double strength=LumenPlate.light(cell.block())*(h<0?.65:1);
            r.halo(r.x(x,z),r.y(x,z,h-.25),(int)(r.scale*(1.2+1.1*strength)),r.glowColor(cell.block()),(int)(92*strength));
        }
        label(g,NUM,r.hue,56,height-173,"0"+(t+1));
        g.setColor(new Color(r.hue));g.fillRect(109,height-183,116,2);
        label(g,TITLE.deriveFont(51f),INK,54,height-103,theme(t));
        label(g,TEXT,0xafbbcc,57,height-52,"前厅与两侧分路    /    离线正交预览");
        g.dispose();write(page,file,.83f);
    }
    public static void main(String[] args)throws Exception{
        ImageIO.setUseCache(false);
        for(int t=0;t<TIERS;t++)sheets[t]=ImageIO.read(new File("build/art/assets/embercrypt/textures/block/vault_"+t+".png"));
        atlas(args[0]);
        if(args.length>1)vista(args[1],args.length>2?Integer.parseInt(args[2])-1:7);
    }
}
