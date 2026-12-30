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
import io.embercrypt.VaultNet.PassageCue;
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
            for(int key:new int[]{32937,35055}){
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
    static void lifecycle(){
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
        world.vault=true;VaultBloom.render(event);VaultBloom.logout(null);
        check(live.isEmpty()&&draws==40,"disconnect cleanup");
    }
    public static void main(String[] args)throws Exception{
        start();transaction();bypass();lifecycle();
        System.out.println("Pass: bloom dimensions, buffer reuse, state rollback on 6 faults, foreign targets, GL 3.2, F9, portal, exit and logout.");
    }
}
