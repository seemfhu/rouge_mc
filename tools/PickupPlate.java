package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Navigation.Camera;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import static java.lang.Math.*;
import static io.embercrypt.client.VaultHud.*;

/** Offline animation fixture. Compile with BookPlate after tools/build.py.
 * The combatants and counters illustrate the scene at 20 ticks/s.
 * Append "harvest" for the water-city gold and XP effects instead of classic Spoils.
 * java -cp build/api:build/classes:build/tests io.embercrypt.client.PickupPlate frames [harvest]
 */
public final class PickupPlate extends BookPlate {
    static final int ROOM=11,DECK=Arena.height(ROOM),HIT=10,COUNT=72;
    static final double CX=.5,CZ=Arena.center(ROOM)+.5,BX=CX+1.92,BZ=CZ-1.92;
    final Camera camera=new Camera(CX,DECK+3.85,CZ,5,W/(double)H);
    final BufferedImage scene=new BufferedImage(W*S,H*S,BufferedImage.TYPE_INT_RGB);
    final Graphics2D pen=(Graphics2D)g.create();
    final Floor floor=new Floor();
    final Hero hero=new Hero();
    public int m_280182_(){return W;}
    public int m_280206_(){return H;}

    static final class Floor extends ClientLevel {
        record Cell(int x,int y,int z){}
        final Map<Cell,BlockState> states=new HashMap<>();
        final BlockState air=new BlockState(){public boolean m_60795_(){return true;}};
        final ResourceKey<Level> key=ResourceKey.m_135785_(null,new ResourceLocation("embercrypt","vault"));
        public ResourceKey<Level> m_46472_(){return key;}
        Floor(){
            var ids=new HashMap<String,Block>();
            BuiltInRegistries.f_256975_=k->ids.computeIfAbsent(k.toString(),n->new Block());
            for(var col:Arena.room(ROOM))for(var b:col.blocks())if(b.y()>=Arena.Y){
                var id=b.block().contains(":")?b.block():"minecraft:"+b.block();
                var block=ids.computeIfAbsent(id,n->new Block());
                states.put(new Cell(col.x(),DECK+b.y()-Arena.Y,col.z()),new BlockState(){
                    public boolean m_60713_(Block other){return other==block;}
                });
            }
        }
        public BlockState m_8055_(BlockPos pos){
            return states.getOrDefault(new Cell(pos.m_123341_(),pos.m_123342_(),pos.m_123343_()),air);
        }
    }
    double feet(double x,double z){
        var support=Ground.read(floor,(int)floor(x),DECK,(int)floor(z));
        if(!support.walkable())throw new IllegalStateException("No floor at "+x+", "+z);
        return DECK+1+support.rise();
    }
    final class Hero extends LocalPlayer {
        double side;
        public double m_20185_(){return CX+side;}
        public double m_20186_(){return feet(m_20185_(),m_20189_());}
        public double m_20189_(){return CZ-side;}
    }
    Point ground(double x,double z){
        var p=camera.project(x,feet(x,z),z);
        return new Point(sx(W,p.x()),sy(H,p.z()));
    }

    PickupPlate()throws Exception{
        pen.scale(S,S);
        box(this,0,0,W,H,0xff090d20);
        var sheet=ImageIO.read(new File("build/art/assets/embercrypt/textures/block/vault_"+ROOM/3+".png"));
        var columns=new ArrayList<>(Arena.room(ROOM));
        columns.sort(Comparator.comparingInt(c->c.x()+c.z()));
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        for(var c:columns)column(c,sheet);
        pen.setPaint(new RadialGradientPaint(W/2f,H*.56f,W*.6f,new float[]{0,.65f,1},
                new Color[]{new Color(0x0b413569,true),new Color(0x45170d34,true),new Color(0xd4080a1b,true)}));
        pen.fillRect(0,0,W,H);
        for(int side:new int[]{-1,1}){
            lamp(158+side*108,76);
            lamp(158+side*130,183);
        }
        var capture=scene.createGraphics();
        capture.drawImage(surface,0,0,null);capture.dispose();
    }

    void column(Arena.Column c,BufferedImage sheet){
        var top=new Polygon();
        var tile=Ground.read(floor,c.x(),DECK,c.z());
        double y=DECK+1+c.halfSteps()*.5+(tile.walkable()?0:.86);
        for(int i=0;i<4;i++){
            var p=camera.project(c.x()+(i<2?0:1),y,c.z()+(i==1||i==2?1:0));
            top.addPoint((int)round(W*S*(1+p.x())*.5),(int)round(H*S*(1+p.z())*.5));
        }
        if(!top.intersects(0,-110,W*S,H*S+110))return;
        int[] x=top.xpoints,z=top.ypoints;
        for(int i=1;i<=2;i++){
            g.setColor(new Color(i==1?0x242240:0x171c33));
            g.fillPolygon(new int[]{x[i],x[i+1],x[i+1],x[i]},new int[]{z[i],z[i+1],z[i+1]+148,z[i]+148},4);
        }
        g.setColor(new Color(!tile.walkable()?0x262742:(c.x()+c.z())%2==0?0x35324e:0x32344f));g.fillPolygon(top);
        String key=c.top().block();
        boolean seal=key.contains(":seal_");
        int n=seal?Integer.parseInt(key.substring(key.indexOf('#')+1)):0;
        int a=seal?n%5:5,b=seal?n/5:!tile.walkable()?3:key.contains(":band_")?2:0;
        var tx=new AffineTransform((x[3]-x[0])/16d,(z[3]-z[0])/16d,(x[1]-x[0])/16d,
                (z[1]-z[0])/16d,x[0],z[0]);
        g.setComposite(AlphaComposite.SrcOver.derive(seal?.48f:b==0?.20f:.52f));
        g.drawImage(sheet.getSubimage(16*a,16*b,16,16),tx,null);
        g.setComposite(AlphaComposite.SrcOver);
        g.setColor(new Color(0x770a0b21,true));g.drawPolygon(top);
        g.setColor(new Color(0x4daca4e6,true));
        g.drawPolyline(new int[]{x[1],x[2],x[3]},new int[]{z[1],z[2],z[3]},3);
    }

    void glow(int x,int y,int r,int c){
        pen.setPaint(new RadialGradientPaint(x,y,r,new float[]{0,.36f,1},
            new Color[]{new Color(c,true),new Color(c&0x4fffffff,true),new Color(c&0xffffff,true)}));
        pen.fillRect(x-r,y-r,r*2,r*2);
    }
    void lamp(int x,int y){
        box(this,x-10,y-3,20,5,0xff191931);box(this,x-7,y-9,14,8,0xff48446b);
        box(this,x-8,y-10,16,2,0xffae875c);box(this,x-5,y-23,10,13,0xff151529);
        box(this,x-3,y-21,6,9,0xffffb256);box(this,x-2,y-20,3,7,0xfffff7c8);
        box(this,x-6,y-24,12,3,0xff9882b5);box(this,x-3,y-26,6,2,0xffcbafd8);
        glow(x,y-16,24,0x84ffab50);
    }
    void shadow(int x,int y){
        pen.setColor(new Color(0x90090c1d,true));pen.fillOval(x-15,y-4,30,9);
    }
    void mage(int t){
        Point pos=ground(hero.m_20185_(),hero.m_20189_());
        int x=pos.x,y=pos.y;
        shadow(x,y);
        int step=t>=12&&t<26||t>=49&&t<63?(int)round(sin((t-12)*PI/3.5)*2):0;
        // Front and rear boots, mantle, scarf, brass collar and the hood's shaded right bevel.
        for(int i:new int[]{-1,1}){
            int boot=x+4*i;
            box(this,boot-3,y-11,6,10+step*i,0xff18152c);
            box(this,boot-2,y-5+step*i,5,2,0xffa36145);
            box(this,boot-2,y-3+step*i,7,3,0xff55304a);
        }
        y-=abs(step)/2+(int)round(sin(4*PI*t/COUNT));
        for(int i=0;i<6;i++){
            int dy=(int)round(2*sin(t*PI/9+i*.6));
            box(this,x-10-2*i,y-19+i+dy,4,8,0xff862642);
            box(this,x-10-2*i,y-19+i+dy,4,3,0xfff4534e);
        }
        box(this,x-9,y-24,17,18,0xff12162b);box(this,x-8,y-23,14,15,0xff11616a);
        box(this,x-4,y-22,10,14,0xff279b93);box(this,x-7,y-12,13,3,0xff703942);
        box(this,x+1,y-12,4,3,0xffffcd6e);box(this,x-9,y-22,18,4,0xfffc6950);
        box(this,x-10,y-38,19,17,0xff0a1624);box(this,x-8,y-40,15,4,0xff153343);
        box(this,x-8,y-38,16,14,0xff207b84);box(this,x-6,y-39,12,3,0xff52dad1);
        box(this,x-3,y-36,14,14,0xff0b3848);box(this,x-2,y-36,13,3,0xff4bd9bd);
        box(this,x-2,y-33,13,2,0xffffc965);box(this,x-1,y-31,12,7,0xff13142b);
        for(int eye:new int[]{1,7})box(this,x+eye,y-29,2,t==52?1:3,0xffbefffe);
        box(this,x-10,y-32,5,7,0xff165967);box(this,x-9,y-31,3,4,0xffdf9f59);
        box(this,x-10,y-18,6,7,0xff0b445c);box(this,x-9,y-12,5,4,0xffdfa356);
        box(this,x+6,y-17,8,5,0xffd5985a);
        int rod=x+13+(t>=4&&t<=8?2:0);
        box(this,rod,y-24,2,19,0xffa15042);box(this,rod,y-23,1,16,0xffffcc71);
        box(this,rod-2,y-25,6,4,0xffffbd63);box(this,rod-1,y-29,4,5,0xff6cffff);
        glow(rod+1,y-27,9,0x7e4dfff7);
    }
    void wisp(int t){
        var p=ground(BX,BZ);
        int x=p.x,y=p.y-21+(int)round(2*sin(PI*t/9));
        if(t<HIT||t>=64){
            int offset=t>=64?COUNT-t:0;
            shadow(x,p.y);glow(x,y,29,0xacff346f);
            for(int i:new int[]{-1,1}){
                int h=x+i*(12+offset);
                box(this,h-3,y-10-offset,6,15,0xff671d4e);
                box(this,h-2,y-12-offset,4,11,0xfff15e77);
                box(this,h-2,y-13-offset,4,3,0xffffcc97);
            }
            for(int i=0;i<11;i++){
                int w=11-i;
                box(this,x-w,y+i,2*w,1,0xffaf325c);box(this,x-w,y-i,2*w,1,0xffff8583);
            }
            box(this,x-7,y-4,14,6,0xff481535);box(this,x-5,y-3,3,3,0xfffdf6af);
            box(this,x+1,y-3,3,3,0xfffdf6af);
            if(t>=4&&t<HIT){
                var a=ground(hero.m_20185_(),hero.m_20189_());
                int u=a.x+14+(x-a.x-14)*(t-4)/6;
                for(int i=0;i<min(9,2*(t-3));i++)box(this,u-3*i,y-4-i/4,4,4,0xffacfffe-(i*22<<24));
                glow(u,y-3,15,0xa457fffa);
            }
        }else if(t<HIT+10){
            int age=t-HIT;
            glow(x,y,21+age*2,((240-23*age)<<24)|0xff8682);
            for(int i=0;i<14;i++){
                double a=i*2*PI/14,d=2+age*(2.0+.8*(i%3));
                box(this,x+(int)(d*cos(a)),y+(int)(d*sin(a)+.15*age*age),3-age/4,3-age/4,((235-23*age)<<24)|0xff9491);
            }
        }
    }
    void status(VaultNet.Frame f,boolean harvest,int xp){
        CollectionBook.frame(this,8,8,110,20,0xeb11172b,0xff706b92);
        label(this,15,14,harvest?"击杀奖励":"月白神殿",0xffe1ccff);label(this,62,14,"离线演示",DIM);
        CollectionBook.frame(this,W-90,8,82,20,0xeb11172b,0xff706b92);
        if(harvest){
            PickupHud.coin(this,W-76,18,.2,255);label(this,W-67,14,""+f.coins(),GOLD);
            PickupHud.shard(this,W-36,18,.2,255);label(this,W-27,14,xp+"/"+Blessings.GOAL,0xff79f8e8);
            return;
        }
        CollectionBook.icon(this,22,W-84,11,14);label(this,W-67,14,""+f.coins(),GOLD);
        CollectionBook.icon(this,30,W-44,11,14);label(this,W-27,14,""+f.potions(),0xffffaff4);
    }

    static double ease(double a){a=max(0,min(1,a));return a*a*(3-2*a);}
    @SuppressWarnings("unchecked")
    void render(File dir,boolean harvest)throws Exception{
        var mc=Minecraft.m_91087_();
        mc.f_91073_=floor;mc.f_91074_=hero;mc.f_91062_=new net.minecraft.client.gui.Font();
        var latest=VaultNet.class.getDeclaredField("latest");latest.setAccessible(true);
        var drops=VaultNet.class.getDeclaredField(harvest?"harvests":"drops");drops.setAccessible(true);
        var queue=(ArrayDeque<Object>)drops.get(null);
        int seed=0x82ed000b;
        dir.mkdirs();
        for(int t=0;t<COUNT;t++){
            double walk=ease((t-12)/14.)-ease((t-49)/14.);
            hero.side=harvest?-1.35+1.35*walk:-1.94+1.48*walk;
            boolean paid=t>=HIT&&t<64;
            int coins=27+(paid?(harvest?6:8):0);
            var f=new VaultNet.Frame(ROOM,1,coins,harvest?0:paid?3:2,0,0,0,0,0,0,0,0,0,0,0);
            latest.set(null,harvest?f.route(seed,Moon.BOSS,1):f);
            if(t==HIT)queue.add(harvest?new VaultNet.HarvestCue(BX,feet(BX,BZ),BZ,0,seed,ROOM/3,6,1)
                :new VaultNet.Burst(BX,feet(BX,BZ),BZ,List.of(),0,0,ROOM/3,8,1,0,0,0));
            if(harvest)Harvest.tick(true);else Spoils.tick(true);
            g.drawImage(scene,0,0,null);
            if(t>=64)g.setComposite(AlphaComposite.SrcOver.derive((float)ease((t-64)/7.)));
            wisp(t);
            g.setComposite(AlphaComposite.SrcOver);
            mage(t);
            if(harvest)Harvest.draw(this,camera,0f);else Spoils.draw(this,camera,0f);
            status(f,harvest,paid?4:3);
            // Hide the counter reset as the preview returns to its opening pose.
            double cut=1-ease(abs(t-64)/7.);
            if(cut>0)box(this,W-89,9,80,18,((int)round(255*cut)<<24)|0x11172b);
            var out=new BufferedImage(W*2,H*2,BufferedImage.TYPE_INT_RGB);
            var scaled=out.createGraphics();
            scaled.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            scaled.drawImage(surface,0,0,W*2,H*2,null);scaled.dispose();
            ImageIO.write(out,"png",new File(dir,String.format(Locale.ROOT,"%03d.png",t)));
        }
        g.dispose();pen.dispose();
    }
    public static void main(String[] args)throws Exception{
        new PickupPlate().render(new File(args[0]),args.length>1&&args[1].equals("harvest"));
    }
}
