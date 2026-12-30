package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Battle.Cast;
import io.embercrypt.Battle.Move;
import io.embercrypt.Navigation.Camera;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import static io.embercrypt.client.VaultHud.*;

/** Offline approximation of hazard areas on the generated terraces. Run with the offline API fixtures only.
 * After tools/build.py, compile this and BookPlate.java to build/tests with -cp build/api:build/classes.
 * java -cp build/api:build/classes:build/tests io.embercrypt.client.ThreatPlate docs/telegraphs.png
 * java -cp build/api:build/classes:build/tests io.embercrypt.client.ThreatPlate docs/rivals.png rivals
 */
public final class ThreatPlate extends BookPlate {
    static final int WIDTH=424,HEIGHT=274;
    static final int[] TONES={0xff97ae,0x6acfff,0xff824a,0xd9b7ff,0xb785ff,0x52e2ca,0xffc259,0x9692ff};
    final Camera camera;
    final int deck,hue;
    final Floor floor;
    final BufferedImage sheet;
    // Ground.read must see both the risers and the correct tier's slabs. Feed it
    // the same columns used by the drawing, translated to their real deck Y.
    private static final class Floor extends ClientLevel {
        record Pos(int x,int y,int z){}
        final HashMap<Pos,BlockState> states=new HashMap<>();
        final BlockState air=new BlockState(){public boolean m_60795_(){return true;}};
        Floor(List<Arena.Column> columns,int deck){
            var ids=new HashMap<String,Block>();
            BuiltInRegistries.f_256975_=key->ids.computeIfAbsent(key.toString(),k->new Block());
            for(var col:columns)for(var c:col.blocks())if(c.y()>=Arena.Y){
                String name=c.block().contains(":")?c.block():"minecraft:"+c.block();
                Block block=ids.computeIfAbsent(name,k->new Block());
                states.put(new Pos(c.x(),deck+c.y()-Arena.Y,c.z()),new BlockState(){
                    public boolean m_60713_(Block b){return b==block;}
                });
            }
        }
        public BlockState m_8055_(BlockPos p){
            return states.getOrDefault(new Pos(p.m_123341_(),p.m_123342_(),p.m_123343_()),air);
        }
    }
    public int m_280182_(){return WIDTH;}
    public int m_280206_(){return HEIGHT;}
    ThreatPlate(int room)throws Exception{
        g.scale(W/(double)WIDTH,H/(double)HEIGHT);
        deck=Arena.height(room);hue=TONES[room/3];
        camera=new Camera(.5,deck+3.2,Arena.center(room)+.5,10.4,WIDTH/(double)HEIGHT);
        sheet=ImageIO.read(new File("build/art/assets/embercrypt/textures/block/vault_"+room/3+".png"));
        var columns=new ArrayList<>(Arena.room(room));
        floor=new Floor(columns,deck);
        g.setPaint(new RadialGradientPaint(WIDTH*S/2,HEIGHT*S/2,WIDTH*S*.53f,
            new float[]{0,1},new Color[]{new Color(0x202c41),new Color(0x070f1c)}));
        g.fillRect(0,0,WIDTH*S,HEIGHT*S);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        columns.sort(Comparator.comparingInt(c->c.x()+c.z()));
        for(var col:columns)drawColumn(col);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_OFF);
    }
    private void drawColumn(Arena.Column col){
        int x=col.x(),z=col.z();
        var tile=Ground.read(floor,x,deck,z);
        boolean open=tile.walkable();
        if(open&&tile.steps!=col.halfSteps())throw new IllegalStateException("Height mismatch at "+x+","+z);
        // Cut obstacles down to a parapet to keep the arena and attacks readable.
        double height=deck+1+(open?tile.rise():col.halfSteps()*.5+.85);
        var top=new Polygon();
        for(int c=0;c<4;c++){
            var pt=camera.project(x+(c<2?0:1),height,z+(c==1||c==2?1:0));
            top.addPoint((int)Math.round(WIDTH*S*(1+pt.x())*.5),(int)Math.round(HEIGHT*S*(1+pt.z())*.5));
        }
        int[] u=top.xpoints,v=top.ypoints;
        int depth=(int)Math.ceil((camera.project(x,deck-.3,z).z()-camera.project(x,height,z).z())*HEIGHT*S*.5);
        for(int i=1;i<=2;i++){
            g.setColor(new Color(i==1?0x172337:0x0c1627));
            g.fillPolygon(new int[]{u[i],u[i+1],u[i+1],u[i]},
                new int[]{v[i],v[i+1],v[i+1]+depth,v[i]+depth},4);
        }
        g.setColor(new Color(!open?0x111b2e:(x+z)%2==0?0x1b2b41:0x213248));
        g.fillPolygon(top);
        g.setColor(new Color(hue|((open?15+tile.steps*13:38)<<24),true));g.fillPolygon(top);
        String key=col.top().block();
        if(open&&tile.steps%2==0&&key.startsWith("embercrypt:")){
            int a=5,b=key.contains(":lamp_")?4:key.contains(":gem_")?3:key.contains(":band_")?1:6;
            if(key.contains(":seal_")){
                int n=Integer.parseInt(key.substring(key.indexOf('#')+1));a=n%5;b=n/5;
            }
            var tx=new AffineTransform((u[3]-u[0])/16d,(v[3]-v[0])/16d,
                                       (u[1]-u[0])/16d,(v[1]-v[0])/16d,u[0],v[0]);
            g.setComposite(AlphaComposite.SrcOver.derive(a<5?.35f:.54f));
            g.drawImage(sheet.getSubimage(a*16,b*16,16,16),tx,null);
            g.setComposite(AlphaComposite.SrcOver);
        }
        g.setColor(new Color(0x50091221,true));g.drawPolygon(top);
        g.setColor(new Color(open?0x24c1e2ff:0x77000000|hue,true));
        g.drawPolyline(new int[]{u[1],u[2],u[3]},new int[]{v[1],v[2],v[3]},3);
    }
    private double feet(double x,double z){
        var t=Ground.read(floor,(int)Math.floor(x),deck,(int)Math.floor(z));
        if(!t.walkable())throw new IllegalStateException("Marker off floor at "+x+","+z);
        return deck+1+t.rise();
    }
    // This AWT diagram has no world rendering events or GL depth buffer.
    private void diagram(List<Cast> casts){
        if(casts.isEmpty())return;
        for(int y=0;y<HEIGHT;y++)for(int x=0;x<WIDTH;x++)for(int step=4;step>=0;step--){
            var p=camera.ray((2.*x+1)/WIDTH-1,(2.*y+1)/HEIGHT-1,deck+1+step*.5);
            var tile=Ground.read(floor,(int)Math.floor(p.x()),deck,(int)Math.floor(p.z()));
            if(!tile.walkable()||tile.steps!=step)continue;
            for(var c:casts)if(c.contains(p.x(),p.z())){
                box(this,x,y,1,1,0x90ff6559);break;
            }
            break;
        }
    }
    private void marker(double x,double z,boolean hero){
        var p=camera.project(x,feet(x,z),z);
        int px=sx(WIDTH,p.x()),py=sy(HEIGHT,p.z());
        int accent=hero?MINT:GOLD;
        for(int d=7;d>=3;d-=2)for(int row=-d;row<=d;row++){
            int a=d-Math.abs(row);
            box(this,px-a,py+row,2*a+1,1,d==5?accent:0xff0b1623);
        }
        if(!hero){
            box(this,px-4,py-10,9,2,accent);
            for(int i=-4;i<=4;i+=4)box(this,px+i-1,py-12,3,3,accent);
        }
    }
    static void sample(Graphics2D page,int n,int tier,int phase,Move move,double distance,double side,double front)throws Exception{
        sample(page,n,tier,phase,move,distance,side,front,tier);
    }
    static void rival(Graphics2D page,int n,int tier,int phase,Move move,double distance,double side,double front)throws Exception{
        // Alternate leaders occupy persistent enemy IDs 18 through 25.
        sample(page,n,tier,phase,move,distance,side,front,18+tier);
    }
    private static void sample(Graphics2D page,int n,int tier,int phase,Move move,double distance,double side,double front,int leader)throws Exception{
        int room=tier*3+2;
        var plate=new ThreatPlate(room);
        double ox=.5,oz=Arena.center(room)+.5;
        double bx=ox-distance,bz=oz-distance,tx=ox+.8,tz=oz+.8;
        double px=tx+front+side,pz=tz+front-side;
        var f=new VaultNet.Frame(room,1,12+tier*8,3,0,0,0,0,0,0,0,4+tier*5,0,0,0,0,0,0,
            new CombatStats(Weapon.SWORD,Doctrine.HAWK,900,325,12,40,200,0,0,0,1700,false,false),
            new Skill.Panel(Skill.FIRE,Skill.ALL,3,80,12,0,false,false));
        List<Cast> casts=List.of();
        if(move!=null){
            var lock=Class.forName("io.embercrypt.Patterns").getDeclaredMethod("lock",
                int.class,Move.class,double.class,double.class,double.class,double.class,int.class,int.class);
            lock.setAccessible(true);
            var patterns=(List<?>)lock.invoke(null,1,move,bx,bz,tx,tz,phase,0);
            casts=patterns.stream().map(Cast.class::cast).map(c->new Cast(c.entity(),c.move(),c.x(),c.z(),c.dx(),c.dz(),7,c.total())).toList();
        }
        var b=new Battle(room,0,0,leader,phase==1?72:phase==2?43:24,100,phase,move==null?16:0,casts);
        var latest=VaultNet.class.getDeclaredField("latest");latest.setAccessible(true);latest.set(null,f);
        var battle=VaultNet.class.getDeclaredField("battle");battle.setAccessible(true);battle.set(null,b);
        Minecraft.m_91087_().f_91073_=plate.floor;
        Minecraft.m_91087_().f_91074_=new LocalPlayer(){
            public double m_20185_(){return px;}
            public double m_20186_(){return plate.feet(px,pz);}
            public double m_20189_(){return pz;}
        };
        plate.diagram(casts);
        plate.marker(bx,bz,false);plate.marker(px,pz,true);
        VaultView.u=VaultView.v=-2; // Keep the cursor off the diagram.
        VaultHud.render(plate,f);
        plate.g.dispose();
        page.drawImage(plate.surface,18+n%2*(W*S+12),88+n/2*(H*S+12),null);
    }
    public static void main(String[] args)throws Exception{
        boolean rivals=args.length>1&&"rivals".equals(args[1]);
        var image=new BufferedImage(2*W*S+48,3*H*S+130,BufferedImage.TYPE_INT_RGB);
        var page=image.createGraphics();
        page.setColor(new Color(0x172338));page.fillRect(0,0,image.getWidth(),image.getHeight());
        page.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        page.setFont(new Font("Noto Sans CJK SC",Font.BOLD,34));
        page.setColor(new Color(WHITE));page.drawString(rivals?"烬石地牢    /    新首领招式预警":"烬石地牢    /    首领招式与反击",28,55);
        page.setFont(new Font("Noto Sans CJK SC",Font.BOLD,27));
        page.setColor(new Color(MINT));page.drawString("◆ 玩家",725,54);
        page.setColor(new Color(GOLD));page.drawString("◆ 首领",860,54);
        page.setColor(new Color(0xffff7568));page.drawString("红色   位于危险区",995,54);
        page.setColor(new Color(GOLD));page.drawString("橙色   已在区外",1260,54);
        page.setColor(new Color(DIM));page.drawString("离线示意图",1710,54);
        if(rivals){
            rival(page,0,0,1,Move.WEB,2.35,0,0);
            rival(page,1,1,2,Move.CLAW,2.4,.99,0);
            rival(page,2,2,1,Move.CINDERS,2.05,0,0);
            rival(page,3,5,1,Move.RIPPLE,2.9,2.30,0);
            rival(page,4,6,2,Move.ROAR,.85,1.58,.12);
            rival(page,5,7,3,Move.VOID_EYE,2.85,.12,-.12);
        }else{
            sample(page,0,0,1,Move.CLEAVE,1.6,0,0);
            sample(page,1,1,2,Move.PETALS,3.4,1.22,0);
            sample(page,2,4,2,Move.RIFT,.8,.88,-.7);
            sample(page,3,6,1,Move.SAND,3,0,0);
            sample(page,4,7,3,Move.SKY,2.5,0,.15);
            sample(page,5,7,3,null,1.2,.4,-.55);
        }
        page.dispose();ImageIO.write(image,"png",new File(args[0]));
    }
}
