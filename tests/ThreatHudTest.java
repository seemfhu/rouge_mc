package io.embercrypt;

import java.util.*;
import io.embercrypt.client.VaultView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.event.RenderGuiEvent;
import static io.embercrypt.CombatTest.check;
import static io.embercrypt.Battle.*;

/** The GUI may draw labels, never floor pixels, even when the world renderer did not run. */
public class ThreatHudTest {
    static final int ROOM=23, ORIGIN=-2100224, FLOOR=Arena.height(ROOM)+1;
    static final double X=.5, Z=ORIGIN+Arena.center(ROOM)+.5;
    static class Canvas extends ClientTest.Canvas {
        final int width;
        final Set<String> labels=new HashSet<>();
        int batches;
        Canvas(int width){this.width=width;}
        public int m_280182_(){return width;}
        public void m_286007_(Runnable draw){
            batches++;draw.run();
        }
        public int m_280488_(Font font,String text,int x,int y,int color){
            check(x>=0&&x<width&&y>=0&&y<240,"panel bounds");
            labels.add(text);return 0;
        }
        void draw(Battle state)throws Exception{
            var field=VaultNet.class.getDeclaredField("battle");field.setAccessible(true);field.set(null,state);
            labels.clear();batches=0;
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
    static void checkRegion(Canvas canvas,Cast cast,double x,double z)throws Exception{
        VaultView.anchor(x,FLOOR+1.16,z);
        var fight=state(List.of(cast),0);
        canvas.draw(fight);
        check(canvas.batches==0,"no GUI ground projection "+cast.move());
        check(canvas.labels.containsAll(List.of(fight.name(),"第三阶段",cast.move().hint,cast.move().title)),
            "instruction and health bar "+cast.move());
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        var mc=Minecraft.m_91087_();var hero=new ClientTest.Hero();
        hero.x=X;hero.z=Z;mc.f_91074_=hero;mc.f_91073_=new TierTest.Floor(){
            public BlockState m_8055_(BlockPos pos){return state(pos.m_123342_()==FLOOR-1?"stone":"air");}
        };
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
        check(hud.labels.contains(near.move().title)&&hud.batches==0,"prioritize current hazard");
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
        System.out.println("Pass (HUD doubles): "+Move.values().length+" threat panels at two widths, no HUD marker batches, priority, stagger, clipping and stale packets.");
    }
}
