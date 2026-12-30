package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Battle.Cast;
import io.embercrypt.Battle.Move;
import io.embercrypt.Navigation.Camera;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import static io.embercrypt.client.VaultHud.*;

/** The actual combat overlay on schematic floor tiles. Run with the offline API fixtures only.
 * After tools/build.py, compile this and BookPlate.java to build/tests with -cp build/api:build/classes.
 * java -cp build/api:build/classes:build/tests io.embercrypt.client.ThreatPlate docs/telegraphs.png
 */
public final class ThreatPlate extends BookPlate {
    static final int WIDTH=424,HEIGHT=274;
    final Camera camera;
    final int deck;
    public int m_280182_(){return WIDTH;}
    public int m_280206_(){return HEIGHT;}
    ThreatPlate(int room)throws Exception{
        g.scale(W/(double)WIDTH,H/(double)HEIGHT);
        deck=Arena.height(room)+1;
        camera=new Camera(.5,deck+1.16,Arena.center(room)+.5,9.5,WIDTH/(double)HEIGHT);
        g.setColor(new Color(0x091221));g.fillRect(0,0,WIDTH*S,HEIGHT*S);
        for(var cell:Arena.room(room)){
            var p=new Polygon();
            for(int c=0;c<4;c++){
                var pt=camera.project(cell.x()+(c<2?0:1),deck,cell.z()+(c==1||c==2?1:0));
                p.addPoint((int)Math.round(WIDTH*S*(1+pt.x())*.5),(int)Math.round(HEIGHT*S*(1+pt.z())*.5));
            }
            int radius=cell.x()*cell.x()+(cell.z()-Arena.center(room))*(cell.z()-Arena.center(room));
            int tile=Math.abs(radius-36)<=4?0x384a60:(cell.x()+cell.z())%2==0?0x1d2c42:0x223248;
            g.setColor(new Color(tile));g.fillPolygon(p);
            g.setColor(new Color(0x121d30));g.drawPolygon(p);
        }
    }
    private void marker(double x,double z,boolean hero){
        var p=camera.project(x,deck,z);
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
        var b=new Battle(room,0,0,tier,phase==1?72:phase==2?43:24,100,phase,move==null?16:0,casts);
        var latest=VaultNet.class.getDeclaredField("latest");latest.setAccessible(true);latest.set(null,f);
        var battle=VaultNet.class.getDeclaredField("battle");battle.setAccessible(true);battle.set(null,b);
        Minecraft.m_91087_().f_91074_=new LocalPlayer(){
            public double m_20185_(){return px;}
            public double m_20189_(){return pz;}
        };
        ThreatHud.ground(plate,plate.camera,f);
        plate.marker(bx,bz,false);plate.marker(px,pz,true);
        VaultView.u=VaultView.v=-2; // Keep the cursor off the diagram.
        VaultHud.render(plate,f);
        plate.g.dispose();
        page.drawImage(plate.surface,18+n%2*(W*S+12),88+n/2*(H*S+12),null);
    }
    public static void main(String[] args)throws Exception{
        var image=new BufferedImage(2*W*S+48,3*H*S+130,BufferedImage.TYPE_INT_RGB);
        var page=image.createGraphics();
        page.setColor(new Color(0x172338));page.fillRect(0,0,image.getWidth(),image.getHeight());
        page.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        page.setFont(new Font("Noto Sans CJK SC",Font.BOLD,34));
        page.setColor(new Color(WHITE));page.drawString("烬石地牢    /    首领招式与反击",28,55);
        page.setFont(new Font("Noto Sans CJK SC",Font.BOLD,27));
        page.setColor(new Color(MINT));page.drawString("◆ 玩家",725,54);
        page.setColor(new Color(GOLD));page.drawString("◆ 首领",860,54);
        page.setColor(new Color(0xffff7568));page.drawString("红色   位于危险区",995,54);
        page.setColor(new Color(GOLD));page.drawString("橙色   已在区外",1260,54);
        page.setColor(new Color(DIM));page.drawString("离线示意图",1710,54);
        sample(page,0,0,1,Move.CLEAVE,1.6,0,0);
        sample(page,1,1,2,Move.PETALS,3.4,1.22,0);
        sample(page,2,4,2,Move.RIFT,.8,.88,-.7);
        sample(page,3,6,1,Move.SAND,3,0,0);
        sample(page,4,7,3,Move.SKY,2.5,0,.15);
        sample(page,5,7,3,null,1.2,.4,-.55);
        page.dispose();ImageIO.write(image,"png",new File(args[0]));
    }
}
