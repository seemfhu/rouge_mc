package io.embercrypt;
import io.embercrypt.client.VaultView;
import java.util.*;
import java.lang.reflect.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import static io.embercrypt.CombatTest.check;

public class AimTest {
    static class Target extends CombatTest.Marked {
        Target(){super(5,3,0,true);}
        public double m_20188_(){return 98.6;}
        public double m_20189_(){return 4;}
    }
    static class Ground extends ClientTest.Terrain {
        Target t=new Target();
        public <T extends Entity>List<T> m_45976_(Class<T> kind,AABB box){return List.of(kind.cast(t));}
    }
    static class Hud extends ClientTest.Canvas {
        List<String> lines=new ArrayList<>();
        public int m_280488_(Font font,String text,int x,int y,int color){
            check(x>=0&&y>=0&&x<400&&y<240,"label off-screen "+text);
            lines.add(text);return 0;
        }
        void draw(){lines.clear();VaultView.draw(new RenderGuiEvent.Post(){public Hud getGuiGraphics(){return Hud.this;}});}
        boolean has(String text){return lines.stream().anyMatch(s->s.contains(text));}
    }
    static void tab(int action){
        VaultView.key(new InputEvent.Key(){public int getAction(){return action;} public int getKey(){return 258;}});
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);new EmberCrypt();
        var mc=Minecraft.m_91087_();var p=new ClientTest.Hero();p.x=.5;p.z=4;
        var ground=new Ground();mc.f_91074_=p;mc.f_91073_=ground;
        var tick=new TickEvent.ClientTickEvent();tick.phase=TickEvent.Phase.END;
        VaultView.tick(tick);VaultView.anchor(p.x,98.16,p.z);
        var state=VaultNet.class.getDeclaredField("latest");state.setAccessible(true);
        var hover=VaultView.class.getDeclaredMethod("hoverTarget");hover.setAccessible(true);
        var stats=CombatStats.of(new Kit(null),Weapon.SWORD,6,1.6,0,false);
        state.set(null,new VaultNet.Frame(0,1,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,stats));
        var cam=new Navigation.Camera(p.x,98.16,p.z,VaultView.halfHeight(),VaultView.aspect());
        var pt=cam.project(3,97.8,4);
        check(VaultView.pointer((pt.x()-.18)*800,(pt.z()-.14)*450),"pointer");
        check((int)hover.invoke(null)==5,"body projection");
        VaultView.tick(tick);
        ground.t.x=11;check((int)hover.invoke(null)==0,"outside weapon reach");
        var hud=new Hud();tab(1);hud.draw();
        check(hud.has("命中吸血")&&hud.has("3.25 格")&&hud.has("暴击率")&&hud.has("14 刻"),"sheet");
        tab(0);hud.draw();check(!hud.has("命中吸血"),"release");
        state.set(null,TierTest.frame(0,Journey.Phase.OPEN,0,VaultNet.STYLE));
        tab(1);hud.draw();
        check(hud.has("破军")&&hud.has("鹰隼")&&hud.has("赤契")&&!hud.has("重抽")&&!hud.has("花祠"),"style cards");
        state.set(null,TierTest.frame(0,Journey.Phase.OPEN,0,0));hud.draw();
        check(hud.has("花祠")&&hud.has("猎场")&&!hud.has("进入下一间"),"compact legacy route buttons");
        VaultNet.clear();
        System.out.println("Pass (test doubles): mouse-to-body projection, range, Tab press/release, style choices and route buttons.");
    }
}
