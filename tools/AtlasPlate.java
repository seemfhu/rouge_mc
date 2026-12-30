package io.embercrypt;

import io.embercrypt.Atlas.Node;
import io.embercrypt.Navigation.Point;
import io.embercrypt.Navigation.Tile;
import io.embercrypt.Navigation.Surface;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileOutputStream;
import java.util.*;
import java.util.List;
import javax.imageio.*;
import static io.embercrypt.Arena.*;
import static java.lang.Math.*;

/**
 * Compare three real runs on the same tier. Gold trails are found by A* on the
 * generated decks, with their doors open. No Minecraft or third-party art needed.
 * Compile with RoutePlate and LumenPlate after building the mod.
 */
public final class AtlasPlate {
    private static final int PANEL=712, TOP=140, H=1588, W=PANEL*3;
    private static final int NIGHT=0x0b101c, CREAM=0xfff7e8, GOLD=0xffca66, MUTED=0xadbcd0;
    private static final Font TITLE=new Font("Noto Serif CJK SC",Font.BOLD,47);
    private static final Font SANS=new Font("Noto Sans CJK SC",Font.BOLD,29);
    private static final Font BODY=new Font("Noto Sans CJK SC",Font.PLAIN,24);
    private static final Font NUM=new Font("DejaVu Sans Mono",Font.BOLD,23);
    private static final BufferedImage[] art=new BufferedImage[TIERS];
    private final int seed,tier,hue;
    private final Atlas plan;
    private final List<Column> columns=new ArrayList<>();
    private final Map<Tile,Surface> ground=new HashMap<>();
    private final List<List<Node>> routes=new ArrayList<>();
    private final Set<Integer> chosen=new HashSet<>();
    private final ArrayList<Point> trail=new ArrayList<>();
    private final double pitch,midX,midZ;

    private static void write(BufferedImage image,String path)throws Exception{
        var encoder=ImageIO.getImageWritersByFormatName("jpeg").next();
        var opt=encoder.getDefaultWriteParam();
        opt.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        opt.setCompressionQuality(.89f);
        try(var dst=new FileOutputStream(path);var out=ImageIO.createImageOutputStream(dst)){
            encoder.setOutput(out);
            encoder.write(null,new IIOImage(image,null,null),opt);
        }finally{encoder.dispose();}
    }
    private static void pen(Graphics2D g,int rgb){g.setColor(new Color(rgb));}
    private static int mix(int a,int b,double f){return LumenPlate.tint(a,b,f);}
    private static void type(Graphics2D g,Font font,int color,int x,int y,String s){
        g.setFont(font);pen(g,color);g.drawString(s,x,y);
    }
    private static void glow(Graphics2D g,int x,int y,int rad,int rgb,int alpha){
        g.setPaint(new RadialGradientPaint(x,y,rad,new float[]{0,.5f,1},
            new Color[]{new Color((alpha<<24)|rgb,true),new Color((alpha/3<<24)|rgb,true),new Color(rgb,true)}));
        g.fillRect(x-rad,y-rad,rad*2,rad*2);
    }
    private static void starfield(Graphics2D g,int w,int h,int seed){
        pen(g,NIGHT);g.fillRect(0,0,w,h);
        var r=new Random(seed);
        for(int i=0;i<w*h/1800;i++){
            int x=r.nextInt(w),y=r.nextInt(h);
            int size=r.nextInt(6)==0?2:1;
            g.setColor(new Color(201,216,252,22+r.nextInt(98)));
            g.fillRect(x,y,size,size);
            if(r.nextInt(41)==0){
                g.fillRect(x-2,y,6,2);g.fillRect(x,y-2,2,6);
            }
        }
    }
    private void paths(Node n,ArrayList<Node> path){
        path.add(n);
        if(n.role()==Branch.BOSS)routes.add(List.copyOf(path));
        for(int i:n.exits())paths(plan.node(i),path);
        path.remove(path.size()-1);
    }
    private void walk(Point goal){
        if(!trail.isEmpty()){
            var path=Navigation.route(trail.get(trail.size()-1),goal,t->ground.getOrDefault(t,Surface.VOID));
            if(path.isEmpty()||!path.get(path.size()-1).tile().equals(goal.tile()))
                throw new IllegalStateException("No walk to "+goal+" in seed "+seed);
            trail.addAll(path);
        }else trail.add(goal);
    }
    AtlasPlate(int seed,int tier){
        this.seed=seed;this.tier=tier;hue=LumenPlate.tones[tier];
        plan=Atlas.generate(seed,tier);
        for(Node n:plan.nodes())columns.addAll(Arena.chamber(n));
        columns.addAll(Causeways.build(plan));
        columns.sort(Comparator.comparingInt(Column::z));
        int x0=Integer.MAX_VALUE,x1=Integer.MIN_VALUE,z0=x0,z1=x1;
        for(Column c:columns){
            x0=min(x0,c.x());x1=max(x1,c.x());z0=min(z0,c.z());z1=max(z1,c.z());
            boolean gate=c.blocks().stream().anyMatch(b->b.y()==c.top().y()+1&&b.block().equals("purple_stained_glass"));
            var floor=c.walkable()||gate?Surface.level(c.halfSteps()):Surface.BLOCKED;
            if(ground.put(new Tile(c.x(),c.z()),floor)!=null)throw new IllegalStateException("Terrain overlap "+c);
        }
        midX=(x0+x1)*.5;midZ=(z0+z1)*.5;
        pitch=min((PANEL-56.)/(x1-x0+1),(H-TOP-174.)/(z1-z0+1));
        paths(plan.node(0),new ArrayList<>());
        var route=routes.get(floorMod(seed+1,routes.size()));
        Node prev=null;
        for(Node n:route){
            chosen.add(n.index());
            if(prev!=null){
                walk(new Tile(prev.x(),prev.z()-9).center());
                walk(Causeways.via(plan,prev,n));
                walk(new Tile(n.x(),n.z()+9).center());
            }
            walk(new Tile(n.x(),n.z()).center());prev=n;
        }
        System.out.println("Seed "+seed+" / "+plan.nodes().size()+" rooms / "+routes.size()+" routes / "+trail.size()+" path samples");
    }
    private int mx(double x){return (int)round(PANEL*.5+(x-midX)*pitch);}
    private int my(double z){return (int)round((H-TOP+92)*.5+(z-midZ)*pitch);}
    private static int bank(String id){return id.charAt(id.indexOf('_')+1)-'0';}
    private static int[] uv(String id){
        int n=Integer.parseInt(id.substring(id.indexOf('#')+1));
        return new int[]{16*(n<25?n%5:(n-25)%3),16*(n<25?n/5:5+(n-25)/3)};
    }
    private void deck(Graphics2D g,Column c){
        int x=mx(c.x()-.5),y=my(c.z()-.5),w=mx(c.x()+.5)-x,h=my(c.z()+.5)-y;
        int depth=1,steps=c.halfSteps();
        boolean chest=false;
        for(Cell b:c.blocks()){
            depth=max(depth,Y-b.y());
            if(b.block().equals("chest"))chest=true;
        }
        boolean walkable=ground.get(new Tile(c.x(),c.z())).walkable();
        int offset=steps+(walkable?0:3);
        y-=offset;
        int f=17+floorMod(c.x()*151+c.z()*31,8);
        pen(g,mix(NIGHT,hue,f/100.));g.fillRect(x,y+h,w,offset+depth*3);
        pen(g,mix(NIGHT,hue,.12));g.fillRect(x+w-1,y+h,1,offset+depth*3);
        String key=c.top().block();
        int color=mix(hue,CREAM,.13*steps);
        color=mix(NIGHT,color,(walkable?.64:.34)+(f-20)*.013);
        if(key.startsWith("embercrypt:band_"))color=mix(color,GOLD,.32);
        if(key.startsWith("embercrypt:gem_")||key.startsWith("embercrypt:lamp_"))color=mix(hue,CREAM,.85);
        if(chest)color=GOLD;
        pen(g,color);g.fillRect(x,y,w,h);
        pen(g,mix(color,CREAM,.24));g.fillRect(x,y,w,1);
        pen(g,mix(color,NIGHT,.24));g.fillRect(x,y+h-1,w,1);
        if(key.startsWith("embercrypt:seal_")){
            int[] a=uv(key);
            g.drawImage(art[bank(key)],x,y,x+w,y+h,a[0],a[1],a[0]+16,a[1]+16,null);
        }
    }
    private static void dash(Graphics2D g,Shape path){
        g.setStroke(new BasicStroke(11f,1,1));pen(g,0x342539);g.draw(path);
        g.setStroke(new BasicStroke(6f,1,1));pen(g,GOLD);g.draw(path);
        g.setStroke(new BasicStroke(2f,1,1));pen(g,0xfff4c1);g.draw(path);
    }
    private void caption(Graphics2D g,Node n){
        int x=mx(n.x()),y=my(n.z())-1;
        boolean active=chosen.contains(n.index());
        String text=n.role().title;
        Font font=SANS.deriveFont(28f);
        int width=g.getFontMetrics(font).stringWidth(text),a=width/2+17;
        int edge=active?GOLD:mix(NIGHT,hue,.42);
        pen(g,NIGHT);g.fillRoundRect(x-a-2,y-25,2*a+4,53,11,11);
        g.setStroke(new BasicStroke(active?3:2));pen(g,edge);
        g.drawRoundRect(x-a,y-23,2*a,46,9,9);
        type(g,font,active?CREAM:0xd5deed,x-width/2,y+10,text);
    }
    private void panel(Graphics2D canvas,int number){
        var g=(Graphics2D)canvas.create((number-1)*PANEL,TOP,PANEL,H-TOP);
        starfield(g,PANEL,H-TOP,seed);
        glow(g,PANEL/2,(H-TOP)/2,850,hue,19);
        for(Node n:plan.nodes()){
            glow(g,mx(n.x()),my(n.z()),167,hue,chosen.contains(n.index())?65:25);
        }
        for(Column c:columns)deck(g,c);
        Path2D.Float line=new Path2D.Float();
        for(Point p:trail){
            float x=mx(p.tile().x()),y=my(p.tile().z())-ground.get(p.tile()).steps;
            if(line.getCurrentPoint()==null)line.moveTo(x,y);else line.lineTo(x,y);
        }
        dash(g,line);
        for(var b:Causeways.bonuses(plan)){
            int x=mx(b.x()),y=my(b.z())-2;
            int color=b.spring()?0x5dffd3:0xffbd61;
            glow(g,x,y,32,color,98);
            pen(g,0x272137);g.fillRect(x-7,y-7,14,14);
            pen(g,color);g.fillRect(x-5,y-5,10,10);
            pen(g,0xfff6cf);g.fillRect(x-3,y-3,3,3);
        }
        for(Node n:plan.nodes())caption(g,n);
        pen(g,0x293245);g.fillRect(0,0,PANEL,2);
        if(number>1)g.fillRect(0,0,2,H-TOP);
        type(g,NUM.deriveFont(33f),hue,39,71,"0"+number);
        type(g,SANS,CREAM,112,70,plan.nodes().size()+" 个房间    /    "+routes.size()+" 条路线");
        String id="种子  "+seed;
        type(g,BODY,MUTED,PANEL-38-g.getFontMetrics(BODY).stringWidth(id),69,id);
        g.dispose();
    }
    private static void atlas(String file,AtlasPlate[] runs)throws Exception{
        var page=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
        var g=page.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        pen(g,NIGHT);g.fillRect(0,0,W,H);
        int t=runs[0].tier;
        g.drawImage(art[t],42,29,124,111,0,0,80,80,null);
        type(g,TITLE,CREAM,154,88,theme(t)+"  ·  三局路线对照");
        type(g,BODY,MUTED,769,83,"第 "+(t+1)+" 层     /     从前厅向上探索，抵达首领厅");
        dash(g,new java.awt.geom.Line2D.Float(1430,74,1510,74));
        type(g,BODY,GOLD,1530,83,"通关路线示例");
        pen(g,0x5dffd3);g.fillRect(1775,64,18,18);type(g,BODY,CREAM,1805,83,"泉庭");
        pen(g,0xffbd61);g.fillRect(1935,64,18,18);type(g,BODY,CREAM,1965,83,"宝库");
        for(int i=0;i<runs.length;i++)runs[i].panel(g,i+1);
        g.dispose();write(page,file);
    }
    // Only the entrance and its immediate neighbours, leaving the cut at the sealed doors.
    private void isometric(String file)throws Exception{
        int w=2160,h=1530;
        var page=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        var r=new LumenPlate(tier,page);
        r.cells.clear();r.lights.clear();r.filled.clear();
        var g=r.g;
        g.setTransform(new java.awt.geom.AffineTransform());g.setClip(0,0,w,h);
        starfield(g,w,h,seed);glow(g,w/2,h/2,w/2,hue,58);
        double minX=1e5,maxX=-minX,minY=minX,maxY=-minX;
        for(Column col:columns){
            if(col.z()<plan.node(1).z()-9)continue;
            for(Cell raw:col.blocks()){
                String id=raw.block();
                int x=raw.x(),z=raw.z()-plan.node(0).z()+24,v=raw.y()-Y;
                Cell c=new Cell(x,v,z,id);
                r.cells.add(c);
                if(!LumenPlate.translucent(id))r.filled.put(LumenPlate.key(x,v,z),id);
                if(LumenPlate.light(id)>0)r.lights.add(c);
                if(id.startsWith("embercrypt:seal_")){
                    int[] a=uv(id);
                    r.cache.put(id+"+",art[bank(id)].getRGB(a[0],a[1],16,16,null,0,16));
                }
                minX=min(minX,x-z-1);maxX=max(maxX,x-z+1);
                minY=min(minY,(x+z-1)*LumenPlate.slope-v*LumenPlate.rise);
                maxY=max(maxY,(x+z+1)*LumenPlate.slope-(v-1)*LumenPlate.rise);
            }
        }
        r.scale=min((w-160)/(maxX-minX),(h-130)/(maxY-minY));
        r.ox=(w-(minX+maxX)*r.scale)/2;
        r.oy=(h-(minY+maxY)*r.scale)/2;
        r.cells.sort(Comparator.comparingInt(c->c.x()+c.z()+c.y()));
        for(Cell c:r.cells)r.block(c);
        for(Cell c:r.lights){
            int x=c.x(),z=c.z(),v=c.y();
            if(r.has(x,v+1,z)&&r.has(x+1,v,z)&&r.has(x,v,z+1))continue;
            double power=LumenPlate.light(c.block())*(v<0?.5:1);
            glow(g,r.x(x,z),r.y(x,z,v-.25),(int)(r.scale*(1.1+power)),r.glowColor(c.block()),(int)(100*power));
        }
        String title=theme(tier),tag="EMBERCRYPT    /    "+seed,sub="前厅与第一处分路    ·    离线正交预览";
        Font header=TITLE.deriveFont(62f),code=NUM.deriveFont(26f),note=BODY.deriveFont(28f);
        int right=w-88;
        type(g,code,hue,right-g.getFontMetrics(code).stringWidth(tag),104,tag);
        type(g,header,CREAM,right-g.getFontMetrics(header).stringWidth(title),202,title);
        type(g,note,MUTED,right-g.getFontMetrics(note).stringWidth(sub),270,sub);
        g.dispose();write(page,file);
    }
    public static void main(String[] args)throws Exception{
        ImageIO.setUseCache(false);
        for(int i=0;i<TIERS;i++)art[i]=ImageIO.read(new File("build/art/assets/embercrypt/textures/block/vault_"+i+".png"));
        int tier=args.length>=3?Integer.parseInt(args[2])-1:0;
        int[] seeds={5274,5283,5295};
        AtlasPlate[] examples=new AtlasPlate[seeds.length];
        for(int i=0;i<seeds.length;i++)examples[i]=new AtlasPlate(seeds[i],tier);
        atlas(args[0],examples);
        if(args.length>=2)examples[1].isometric(args[1]);
    }
}
