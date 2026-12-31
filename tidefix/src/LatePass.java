package io.embercrypt.client;

import io.embercrypt.Moon;
import io.embercrypt.VaultNet;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent.Stage;
import org.joml.Matrix4f;

/** One decision per world pass. Never rebind a framebuffer or draw through a foreign target.
 * The actual renderer still checks viewport, attachments, transition state and depth. */
final class LatePass {
    private static final LatePass PORTAL=new LatePass(true), WEATHER=new LatePass(false);
    private final boolean gate;
    private final Matrix4f world;
    private boolean armed, eligible, deferred, atEnd;
    private int tick,seed,room,node,origin;
    private Object level,camera;
    private int submissions, delayed, waits;
    private LatePass(boolean portal){gate=portal;world=gate?new Matrix4f():null;}
    static Stage portal(RenderLevelStageEvent e){return PORTAL.route(e);}
    static Stage rain(RenderLevelStageEvent e){return WEATHER.route(e);}
    static Matrix4f portalMatrix(RenderLevelStageEvent e){
        // Forge 47 passes a different PoseStack at AFTER_LEVEL.
        if(PORTAL.atEnd)return PORTAL.world;
        return new Matrix4f(e.getProjectionMatrix()).mul(e.getPoseStack().m_85850_().m_252922_());
    }
    private void reset(){
        armed=eligible=deferred=atEnd=false;
        camera=level=null;
    }
    static void resetAll(){PORTAL.reset();WEATHER.reset();}
    private void begin(RenderLevelStageEvent e){
        reset();
        armed=true;
        if(!VaultView.active())return;
        VaultNet.Frame f=FloorTide.scene();
        if(f==null)return;
        room=f.room(); node=f.node(); origin=f.origin(); seed=f.seed();
        if(room<0 || room>=24 || !(gate ? room<12 && room%3==2 && node==6 && Moon.five(seed)
                                         : Moon.storm(seed,room/3)))return;
        level=Minecraft.m_91087_().f_91073_;
        if(level==null)return;
        tick=e.getRenderTick();camera=e.getCamera();
        if(gate)world.set(e.getProjectionMatrix()).mul(e.getPoseStack().m_85850_().m_252922_());
        eligible=true;
    }
    private boolean current(RenderLevelStageEvent e){
        if(level!=Minecraft.m_91087_().f_91073_ || tick!=e.getRenderTick() ||
           camera!=e.getCamera() || !VaultView.active())return false;
        VaultNet.Frame f=FloorTide.scene();
        return f!=null && seed==f.seed() && room==f.room() && origin==f.origin() && node==f.node();
    }
    // Replaces just the constant compared to event.getStage() in each subscriber.
    // A null match means this event cannot run the late pass. Early weather is unchanged.
    private Stage route(RenderLevelStageEvent e){
        Stage s=e.getStage();
        if(s==Stage.AFTER_SKY){reset();return null;}
        if(s==Stage.AFTER_CUTOUT_BLOCKS){begin(e);return null;}
        if(!armed || (s!=Stage.AFTER_TRIPWIRE_BLOCKS && s!=Stage.AFTER_LEVEL))return null;
        if(!eligible){
            armed=false;
            return s==Stage.AFTER_TRIPWIRE_BLOCKS?s:null; // preserve the inactive renderer's cleanup
        }
        if(!current(e)){reset();return null;}
        if(s==Stage.AFTER_TRIPWIRE_BLOCKS){
            if(deferred)return null;
            if(!PortalSurface.mainTarget(Minecraft.m_91087_().m_91385_())){
                // Decide BEFORE StormFront.draw consumes this frame's early capture.
                deferred=true; waits++;
                return null;
            }
        }
        armed=false;
        atEnd=s==Stage.AFTER_LEVEL;
        return s;
    }
    static void submitted(boolean portal){
        LatePass p=portal?PORTAL:WEATHER;
        p.submissions++;
        if(p.atEnd)p.delayed++;
    }
    private String report(){return waits+"/"+delayed+"/"+submissions;}
    static String summary(){return " route[defer/endDraw/allDraw] gate="+PORTAL.report()+" rain="+WEATHER.report();}
}
