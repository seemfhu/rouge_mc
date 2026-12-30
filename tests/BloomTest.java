package io.embercrypt.client;

import java.io.IOException;
import java.util.*;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.event.*;
import io.embercrypt.VaultNet;
import io.embercrypt.VaultNet.PassageCue;
import static io.embercrypt.VaultNet.PassageCue.*;
import org.lwjgl.opengl.GL;
import static org.lwjgl.opengl.GL33C.*;

/** Render boundary tests using the compile-only GL double. */
public final class BloomTest {
    static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    static RenderTarget target(int w,int h){
        var rt=Minecraft.m_91087_().m_91385_();
        rt.f_83915_=w;rt.f_83916_=h;rt.f_83920_=17;
        glBindFramebuffer(36160,17);
        glViewport(0,0,w,h);
        return rt;
    }
    static void start(){
        glUseProgram(9);glBindVertexArray(12);
        glDepthMask(true);glEnable(2884);glEnable(2929);glEnable(3042);
        glBlendEquationSeparate(32778,32778);glBlendFuncSeparate(770,771,1,0);
        for(int i=0;i<3;i++){glActiveTexture(33984+i);glBindTexture(3553,80+i);}
        glActiveTexture(33987);
        glBindSampler(0,76);
    }
    static void transaction()throws Exception{
        int[][] sizes={{961,541,4},{1920,1080,5},{3840,2160,6},{511,371,4}};
        try(var bloom=new VaultBloom()){
            for(var dim:sizes){
                var rt=target(dim[0],dim[1]);
                var before=Map.copyOf(state);var flags=Set.copyOf(enabled);
                var vp=viewport.clone();
                draws=allocations=samplerChanges=0;
                bloom.draw(rt,1);
                int count=dim[2];
                check(draws==2*count&&allocations==count&&live.size()==count*2+2,"bounded texture pyramid");
                check(before.equals(state)&&flags.equals(enabled)&&Arrays.equals(viewport,vp),"state after resize");
                int generated=serial;
                bloom.draw(rt,1.65f);
                check(draws==4*count&&serial==generated&&allocations==count,"no per-frame allocations");
                check(before.equals(state)&&samplerChanges==4,"restore sampler and state after reuse");
            }
        }
        check(live.isEmpty()&&attachments.isEmpty()&&depthCopies==0&&colourCopies==0,"no leaks or framebuffer copies");
        var rt=target(1600,900);
        for(int fail=3;fail<=8;fail++){
            failAt=fail;checks=draws=0;
            var before=Map.copyOf(state);var flags=Set.copyOf(enabled);int[] vp=viewport.clone();
            boolean caught=false;
            try(var bloom=new VaultBloom()){
                bloom.draw(rt,1);
            }catch(IOException|IllegalStateException ex){caught=true;}
            check(caught&&live.isEmpty()&&attachments.isEmpty(),"allocation rollback "+fail);
            check(before.equals(state)&&flags.equals(enabled)&&Arrays.equals(viewport,vp),"restore state after failure "+fail);
        }
        failAt=0;
    }
    static void bypass()throws Exception{
        var rt=target(1600,900);
        int generated=serial;draws=0;
        try(var b=new VaultBloom()){
            b.draw(rt,0);
            state.put(36006,51);b.draw(rt,1);state.put(36006,17);
            state.put(36010,52);b.draw(rt,1);state.put(36010,17);
            for(int key:new int[]{32937,34854,35055}){
                state.put(key,4);b.draw(rt,1);state.remove(key);
            }
            for(int key:new int[]{3089,2960}){
                glEnable(key);b.draw(rt,1);glDisable(key);
            }
            glViewport(2,3,700,400);b.draw(rt,1);glViewport(0,0,1600,900);
            attachmentType=36161;b.draw(rt,1);attachmentType=5890;
            attachment=0;b.draw(rt,1);attachment=71;
            b.draw(target(0,0),1);
            check(generated==serial&&draws==0,"bypass disabled, minimized, clipped and foreign targets");
            GL.getCapabilities().OpenGL33=false;samplerChanges=0;
            b.draw(target(1600,900),1);
            check(samplerChanges==0&&draws==10,"GL 3.2 has no samplers");
            GL.getCapabilities().OpenGL33=true;
        }
    }
    static void particleStages(RenderLevelStageEvent late){
        var start=new RenderLevelStageEvent(){public Stage getStage(){return Stage.AFTER_CUTOUT_BLOCKS;}};
        var early=new RenderLevelStageEvent(){public Stage getStage(){return Stage.AFTER_TRIPWIRE_BLOCKS;}};
        VaultBloom.render(start);
        int base=draws,buffers=allocations;
        peakMerges=0;
        var first=Map.copyOf(state);var flags=Set.copyOf(enabled);
        VaultBloom.render(early);
        check(draws==base+1&&first.equals(state)&&flags.equals(enabled),"only prefilter before spells");
        // Model an additive lightning layer that enables depth writes.
        glEnable(3042);glDepthMask(true);
        glBlendEquationSeparate(32774,32774);glBlendFuncSeparate(1,1,1,1);
        var after=Map.copyOf(state);
        VaultBloom.render(late);
        check(draws==base+11&&peakMerges==1&&buffers==allocations,"one peak merge, no doubled halo or new texture");
        check(after.equals(state)&&flags.equals(enabled),"preserve particle layer state");
        VaultBloom.render(late);
        check(draws==base+21&&peakMerges==1,"late-only renderer never uses stale prefilter");
        VaultBloom.render(early);attachment=72;VaultBloom.render(late);attachment=71;
        check(peakMerges==1,"discard changed scene target");
        VaultBloom.render(early);VaultBloom.render(start);VaultBloom.render(late);
        check(peakMerges==1,"no reuse across interrupted world frames");
        glBindFramebuffer(36160,19);VaultBloom.render(early);glBindFramebuffer(36160,17);
        VaultBloom.render(late);
        check(peakMerges==1&&buffers==allocations,"foreign particle target falls back to final scene");
        VaultBloom.render(early);FloorTide.receive(new PassageCue(90,FLOOR,3,0),System.nanoTime());
        VaultBloom.render(late);FloorTide.logout(null);VaultBloom.render(late);
        check(peakMerges==1,"discard interrupted prefilter on transfer");
    }
    @SuppressWarnings("unchecked")
    static void transfers(RenderLevelStageEvent event,InputEvent.Key key)throws Exception{
        var mc=Minecraft.m_91087_();
        var field=VaultNet.class.getDeclaredField("cues");field.setAccessible(true);
        var queue=(Deque<PassageCue>)field.get(null);
        var early=new RenderLevelStageEvent(){public Stage getStage(){return Stage.AFTER_CUTOUT_BLOCKS;}};
        var skip=new InputEvent.Key(){public int getKey(){return 296;}public int getAction(){return 1;}};
        int next=92;
        for(int mode:new int[]{FLOOR,ENTRY,VICTORY,FAILURE}){
            int token=next++;
            queue.addLast(new PassageCue(token,mode,3,0));
            // Cue delivered between ticks. Cover renderers that omit the terrain event too.
            FloorTide.beforeWorldEffects(mode==FLOOR?early:event);
            check(queue.isEmpty()&&FloorTide.active(),"consume before material and bloom passes");
            int before=draws,allocated=allocations;
            VaultBloom.key(key);
            VaultBloom.render(new RenderLevelStageEvent(){public Stage getStage(){return Stage.AFTER_TRIPWIRE_BLOCKS;}});
            VaultBloom.render(event);
            check(draws==before&&allocations==allocated,"no bloom on first film frame "+mode);
            FloorTide.skip(skip);
            if(mode!=FAILURE){
                FloorTide.receive(new PassageCue(token-1,ARRIVE,3,0),System.nanoTime());
                VaultBloom.key(key);VaultBloom.render(event);
                check(!FloorTide.active()&&FloorTide.pauseEffects()&&draws==before,"hold across early F7");
                FloorTide.receive(new PassageCue(token,ARRIVE,3,0),System.nanoTime());
            }
            long now=System.nanoTime();
            check(!FloorTide.pauseEffects()&&FloorTide.bloomScale(now)==0f,"first clean frame");
            float previous=0;
            for(int i=1;i<=5;i++){
                float gain=FloorTide.bloomScale(now+i*50_000_000L);
                check(gain>previous&&gain<=1&&(gain==1)==(i==5),"smooth restore "+mode);
                previous=gain;
            }
            VaultBloom.render(event);
            check(draws==before+10&&allocations==allocated,"restore original preset, reuse targets");
        }
        int before=draws;
        for(var screen:new Screen[]{new net.minecraft.client.gui.screens.ProgressScreen(),
                new net.minecraft.client.gui.screens.ReceivingLevelScreen()}){
            mc.f_91080_=screen;VaultBloom.render(event);
        }
        mc.f_91080_=null;
        check(before==draws,"no radiance on loading screens");
        long now=System.nanoTime();
        FloorTide.receive(new PassageCue(400,FLOOR,3,0),now);
        FloorTide.skip(skip);
        check(FloorTide.bloomScale(now+11_000_000_000L)==0,"await slow source");
        check(FloorTide.bloomScale(now+13_000_000_000L)==0,"lost arrival still has a clean frame");
        float afterHitch=FloorTide.bloomScale(now+15_000_000_000L);
        check(afterHitch>0&&afterHitch<.12,"bound recovery after a hitch");
        FloorTide.receive(new PassageCue(400,CANCEL,3,0),System.nanoTime());
        FloorTide.logout(null);
        check(FloorTide.bloomScale(System.nanoTime())==1,"disconnect resets fade");
    }
    static void lifecycle()throws Exception{
        var mc=Minecraft.m_91087_();mc.f_91074_=new LocalPlayer();
        var world=new ClientLevel(){
            boolean vault;
            @Override public ResourceKey<Level> m_46472_(){
                return ResourceKey.m_135785_(net.minecraft.core.registries.Registries.f_256858_,
                    vault?new ResourceLocation("embercrypt","vault"):new ResourceLocation("minecraft","overworld"));
            }
        };
        mc.f_91073_=world;
        var event=new RenderLevelStageEvent();
        var key=new InputEvent.Key(){public int getKey(){return 298;}public int getAction(){return 1;}};
        draws=0;
        VaultBloom.key(key);VaultBloom.render(event);
        world.vault=true;
        VaultBloom.render(new RenderLevelStageEvent(){public Stage getStage(){return Stage.AFTER_CUTOUT_BLOCKS;}});
        FloorTide.receive(new PassageCue(22,PassageCue.FLOOR,3,0),System.nanoTime());
        VaultBloom.key(key);VaultBloom.render(event);FloorTide.logout(null);
        check(draws==0&&live.isEmpty(),"skip overworld, early stages, and active transition");
        mc.f_91080_=new Screen();VaultBloom.key(key);mc.f_91080_=null;
        VaultBloom.render(event);check(draws==10,"soft by default");
        VaultBloom.key(key);VaultBloom.render(event);check(draws==20,"strong");
        VaultBloom.key(key);VaultBloom.render(event);check(draws==20&&live.isEmpty(),"off releases GPU objects");
        VaultBloom.key(key);VaultBloom.render(event);check(draws==30,"soft again");
        world.vault=false;VaultBloom.render(event);
        check(live.isEmpty()&&draws==30,"exit cleanup");
        world.vault=true;VaultBloom.render(event);
        check(draws==40,"world re-entry");
        particleStages(event);
        int base=draws;
        transfers(event,key);
        check(draws==base+40,"exactly one bloom pyramid after each transfer");
        VaultBloom.logout(null);
        check(live.isEmpty()&&draws==base+40,"disconnect cleanup");
    }
    public static void main(String[] args)throws Exception{
        start();transaction();bypass();lifecycle();
        System.out.println("Pass: bloom dimensions, buffer reuse, state rollback on 6 faults, foreign targets, GL 3.2, F9, queued films, skipped trips, clean frame, gradual restore, exit and logout.");
    }
}
