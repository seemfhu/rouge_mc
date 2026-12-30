package io.embercrypt;

import java.util.*;
import io.embercrypt.client.VaultView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraftforge.client.event.RenderGuiEvent;
import static io.embercrypt.CombatTest.check;
import static io.embercrypt.Battle.*;

/** Compare what is painted with server hit tests, including the safe centre of a ring.
 * Mask coordinates are quantized to GUI pixels; skip points within 3px of an edge. */
public class ThreatHudTest {
    static final int ROOM=23, ORIGIN=-2100224, FLOOR=Arena.height(ROOM)+1;
    static final double X=.5, Z=ORIGIN+Arena.center(ROOM)+.5;
    static class Canvas extends ClientTest.Canvas {
        final int width;
        final Set<String> labels=new HashSet<>();
        final BitSet filled=new BitSet();
        boolean managed;
        int strips,batches;
        Canvas(int width){this.width=width;}
        public int m_280182_(){return width;}
        public void m_286007_(Runnable draw){
            batches++;managed=true;draw.run();managed=false;
        }
        public void m_280509_(int x,int y,int r,int b,int c){
            super.m_280509_(x,y,r,b,c);
            if(!managed)return;
            check(x>=0&&y>=0&&r<=width&&b<=240,"clip to visible area");
            strips++;
            for(;y<b;y++)filled.set(y*width+x,y*width+r);
        }
        public int m_280488_(Font font,String text,int x,int y,int color){
            check(x>=0&&x<width&&y>=0&&y<240,"panel bounds");
            labels.add(text);return 0;
        }
        void draw(Battle state)throws Exception{
            var field=VaultNet.class.getDeclaredField("battle");field.setAccessible(true);field.set(null,state);
            labels.clear();filled.clear();strips=batches=0;
            VaultView.draw(new RenderGuiEvent.Post(){public Canvas getGuiGraphics(){return Canvas.this;}});
        }
    }
    static void frame(int phase,int offer)throws Exception{
        var field=VaultNet.class.getDeclaredField("latest");field.setAccessible(true);
        field.set(null,new VaultNet.Frame(ROOM,phase,10,3,0,offer,0,0,0,0,0,0,ORIGIN,0,0));
    }
    static Battle state(List<Cast> attacks,int recovery){
        return new Battle(ROOM,ORIGIN,0,7,80,260,3,recovery,attacks);
    }
    static boolean hit(Cast cast,Navigation.Camera camera,int w,int x,int y){
        var p=camera.ray(2d*x/w-1,y/120d-1,FLOOR);
        return cast.contains(p.x(),p.z());
    }
    static void checkRegion(Canvas canvas,Cast cast,double x,double z)throws Exception{
        int w=canvas.width;
        var cam=new Navigation.Camera(x,FLOOR+1.16,z,VaultView.halfHeight(),VaultView.aspect());
        VaultView.anchor(x,cam.y(),z);
        var fight=state(List.of(cast),0);
        canvas.draw(fight);
        check(canvas.batches==1&&canvas.strips>0&&canvas.strips<1100,"batched strips "+cast.move());
        check(canvas.labels.containsAll(List.of(fight.name(),"第三阶段",cast.move().hint,cast.move().title)),
            "instruction and health bar "+cast.move());
        int safe=0,risk=0;
        for(int px=3;px<w-3;px+=5)for(int py=3;py<237;py+=5){
            boolean expected=hit(cast,cam,w,px,py);
            if(expected!=hit(cast,cam,w,px-3,py)||expected!=hit(cast,cam,w,px+3,py)
              ||expected!=hit(cast,cam,w,px,py-3)||expected!=hit(cast,cam,w,px,py+3))continue;
            check(expected==canvas.filled.get(py*w+px),"footprint "+cast.move()+" @ "+px+","+py);
            if(expected)risk++;else safe++;
        }
        check(risk>0&&safe>0,"attack and escape both visible "+cast.move());
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        var mc=Minecraft.m_91087_();var hero=new ClientTest.Hero();
        hero.x=X;hero.z=Z;mc.f_91074_=hero;mc.f_91073_=new AimTest.Ground();
        frame(1,0);
        var hud=new Canvas(400);
        var small=new Canvas(320);
        for(Move move:Move.values()){
            var cast=new Cast(41,move,X,Z,.8,.6,9,24);
            checkRegion(hud,cast,X,Z);
            checkRegion(small,cast,X+.73,Z-.61);
        }
        var near=new Cast(41,Move.RUNE,X,Z,1,0,12,24);
        var far=new Cast(42,Move.WARD,X+5,Z,1,0,5,24);
        var focus=state(List.of(far,near),0);
        hud.draw(focus);
        check(hud.labels.contains(near.move().title)&&hud.batches==1,"prioritize current hazard");
        hud.draw(state(List.of(),15));
        check(hud.labels.stream().anyMatch(s->s.contains("反击 +25%")&&s.contains("0.8s"))&&hud.batches==0,"recovery");
        for(Battle other:List.of(new Battle(ROOM-1,ORIGIN,0,7,40,60,1,0,List.of(near)),
            new Battle(ROOM,ORIGIN,1,7,40,60,1,0,List.of(near)),new Battle(ROOM,0,0,7,40,60,1,0,List.of(near)))){
            hud.draw(other);
            check(hud.batches==0&&!hud.labels.contains(other.name()),"stale packet");
        }
        frame(2,0);hud.draw(focus);
        check(hud.batches==0&&!hud.labels.contains(focus.name()),"clear after battle");
        frame(1,VaultNet.STYLE);hud.draw(focus);
        check(hud.batches==0&&!hud.labels.contains(focus.name()),"no overlap with rewards");
        var latest=VaultNet.class.getDeclaredField("latest");latest.setAccessible(true);
        latest.set(null,BookTest.frame(41));
        hud.draw(new Battle(0,0,0,-1,0,0,1,0,List.of(near)));
        PickerTest.press(VaultKeys.DASH);
        var delay=VaultView.class.getDeclaredField("evadeTicks");delay.setAccessible(true);
        check(delay.getInt(null)==13,"manual dash suspends pursuit through impact");
        VaultNet.clear();check(VaultNet.battle()==null,"world unload");
        System.out.println("Pass (HUD doubles): "+Move.values().length+" threat masks at two widths, warning priority, stagger, clipping, stale packets and choice screens.");
    }
}
