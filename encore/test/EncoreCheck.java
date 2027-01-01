package io.embercrypt.client;
import static org.lwjgl.opengl.GL33C.*;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import java.util.*;
public final class EncoreCheck {
    static final class Player extends LocalPlayer {
        double x=0,z=66;
        float yaw;
        @Override public double m_20185_(){return x+.5;}
        @Override public double m_20189_(){return z+.5;}
        @Override public double m_20186_(){return 80;}
        @Override public void m_146922_(float f){yaw=f;}
    }
    static final class Move extends MovementInputUpdateEvent {
        public Input getInput(){return in;}
        final Input in=new Input();
    }
    static final class Draw extends RenderLevelStageEvent {
        public Stage getStage(){return Stage.AFTER_CUTOUT_BLOCKS;}
    }
    static void walk(Player p,double x,double z){
        EncoreView.goal(x,z);
        for(int i=0;i<830 && EncoreView.walking;i++){
            Move m=new Move();
            EncoreView.move(m);
            double d=m.in.f_108567_*.22,rad=Math.toRadians(p.yaw);
            p.x-=Math.sin(rad)*d;
            p.z+=Math.cos(rad)*d;
            assert (Math.abs(p.x)<4.22 && p.z>=46 && p.z<71.22)||Math.hypot(p.x,p.z)<48.3 : "rim "+p.x+","+p.z;
        }
        assert !EncoreView.walking && Math.hypot(p.x-x,p.z-z)<.27 : "goal "+x+","+z;
    }
    public static void main(String[] args)throws Exception{
        var mc=Minecraft.m_91087_();
        assert !EncoreView.active();
        var p=new Player();
        mc.f_91074_=p;
        mc.f_91073_=new ClientLevel(){
            public ResourceKey<Level> m_46472_(){
                return ResourceKey.m_135785_(Registries.f_256858_,new ResourceLocation("embercrypt","encore"));
            }
        };
        var tick=new TickEvent.ClientTickEvent();
        tick.phase=TickEvent.Phase.END;
        EncoreView.tick(tick);
        assert EncoreView.active() && EncoreView.ticks<0;
        walk(p,23,-21);walk(p,0,66);walk(p,-30,33);walk(p,-3.5,70);walk(p,0,-32);
        EncoreView.tick(tick);
        assert EncoreView.ticks==0;
        for(int z=-32;z>=-47;z--){
            p.z=z;EncoreView.eye(p,1);
            double s=Math.sin(Math.toRadians(36)),c=Math.cos(Math.toRadians(36));
            for(float a:new float[]{16f/9,20f/9,21f/9}){
                double h=EncoreView.height(a);
                assert (p.z-EncoreView.focusZ)*s < .43*h;
                assert (EncoreView.focusZ+54)*s+11.5*c < .43*h;
            }
        }
        var mesh=new EncoreMesh(24000);
        for(int i=0;i<128;i++){
            float beat=.25f*i;
            mesh.solid(beat,1,true);mesh.vertices.clear();
            mesh.soft(beat,-35,-45,232,104,true);mesh.vertices.clear();
            mesh.lights(beat,1,true,true);mesh.vertices.clear();
        }
        System.out.println("Client geometry, bridge steering, input and 16:9 / 20:9 / 21:9 headroom OK");
        glEnable(2884);glDisable(2929);glEnable(3042);glBindVertexArray(92);glBindBuffer(34962,19);
        glActiveTexture(33984);glBindTexture(3553,101);glActiveTexture(33987);
        glDepthMask(false);glDepthFunc(513);glUseProgram(9);
        glBlendFuncSeparate(1,2,3,4);glBlendEquationSeparate(32774,32774);
        int[] keys={35725,34229,34964,34016,2932,32969,32968,32971,32970,32777,34877,33984,2930,3314,3315,3316,3317};
        int[] before=Arrays.stream(keys).map(k->glGetInteger(k)).toArray();
        var caps=new HashSet<>(enabled);
        for(int i=0;i<4;i++) EncoreRender.render(new Draw());
        assert draws==12 && waterUploads==1 && depthCopies==0 && colourCopies==0;
        assert caps.equals(enabled);
        if(!Arrays.equals(before,Arrays.stream(keys).map(k->glGetInteger(k)).toArray()))throw new AssertionError("leaked GL state");
        mc.f_91073_=null;EncoreRender.render(new Draw());EncoreView.tick(tick);
        assert live.isEmpty() && !EncoreView.active() && !EncoreView.walking;
        System.out.println("Offline GL state OK, 3 draws/frame, 1 atlas per visit, 0 framebuffer copies, resources released");
    }
}
