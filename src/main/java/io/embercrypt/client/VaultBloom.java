package io.embercrypt.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL;
import java.io.IOException;
import static org.lwjgl.opengl.GL33C.*;

/** Keep the scene highlights from before spell particles, then combine them
 * with the final bright pixels in the same first mip. One shared blur chain,
 * no readback and no extra colour or depth attachments. */
@Mod.EventBusSubscriber(modid="embercrypt",value=Dist.CLIENT)
public final class VaultBloom implements AutoCloseable {
    private static final System.Logger LOG=System.getLogger("embercrypt.bloom");
    private static final int TEX=3553,FBO=36160,COLOR=36064,BLEND=3042;
    private static final VaultBloom WORLD=new VaultBloom();
    private static final float[] GAIN={0f,1f,1.65f};
    private static final String[] LABEL={"关闭","柔光","炫光"};
    private static int preset=1;
    private static boolean unavailable;
    private final int[] textures=new int[6],targets=new int[6],viewport=new int[4];
    private int program,vao,stage,gain,width,height,levels;
    private int earlyScene,earlyTarget;

    @SubscribeEvent public static void key(InputEvent.Key e){
        if(e.getKey()!=298||e.getAction()!=1||!VaultView.active()||FloorTide.pauseEffects())return;
        var mc=Minecraft.m_91087_();
        if(mc.f_91080_!=null||mc.f_91074_==null)return;
        if((e.getModifiers()&1)!=0){Lagoon.toggle();return;} // Shift+F9
        preset=unavailable?0:(preset+1)%GAIN.length;
        unavailable=false;
        mc.f_91074_.m_5661_(Component.m_237113_("地牢泛光 · "+LABEL[preset]),true);
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event){
        var stage=event.getStage();
        if(stage==RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS){WORLD.earlyScene=0;return;}
        boolean early=stage==RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS;
        if(!early&&stage!=RenderLevelStageEvent.Stage.AFTER_LEVEL)return;
        var mc=Minecraft.m_91087_();
        if(preset==0||!VaultView.active()||mc.f_91074_==null){
            WORLD.close();
            return;
        }
        if(unavailable)return;
        if(early)WORLD.earlyScene=0;
        // Advance the transfer fade only once, in the final world pass.
        float level=early?(FloorTide.prefilterAllowed()?1:0):FloorTide.bloomScale(System.nanoTime());
        if(level<=0){WORLD.earlyScene=0;return;}
        try{
            WORLD.filter(mc.m_91385_(),GAIN[preset]*level,early);
        }catch(IOException|RuntimeException|LinkageError ex){
            unavailable=true;
            WORLD.close();
            LOG.log(System.Logger.Level.WARNING,"Dungeon bloom disabled. F9 turns it off, then retries.",ex);
        }
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){
        WORLD.close();
        unavailable=false;
    }

    // Keep the broad halo at a similar fraction of the window on HD and UHD.
    static int depth(int w,int h){
        int side=Math.min(w,h);
        return side<=720?4:side<=1440?5:6;
    }
    private static int size(int n,int i){
        int scale=1<<(i+1);
        return (n+scale-1)/scale;
    }
    private void prepare(int w,int h)throws IOException{
        if(program==0){
            program=PortalSurface.link(PortalSurface.resource("bloom.frag"));
            vao=glGenVertexArrays();
            if(vao==0)throw new IOException("No bloom vertex array");
            glUseProgram(program);
            glUniform1i(glGetUniformLocation(program,"Source"),0);
            stage=glGetUniformLocation(program,"Pass");
            gain=glGetUniformLocation(program,"Gain");
        }
        if(width==w&&height==h)return;
        releaseLayers();
        levels=depth(w,h);
        for(int i=0;i<levels;i++){
            textures[i]=glGenTextures();
            targets[i]=glGenFramebuffers();
            if(textures[i]==0||targets[i]==0)throw new IOException("No bloom attachment");
            glBindTexture(TEX,textures[i]);
            glTexParameteri(TEX,10241,9729);glTexParameteri(TEX,10240,9729);
            glTexParameteri(TEX,10242,33071);glTexParameteri(TEX,10243,33071);
            // R11F_G11F_B10F. Four bytes per pixel, fractional light survives each blur.
            glTexImage2D(TEX,0,35898,size(w,i),size(h,i),0,6407,5126,0L);
            glBindFramebuffer(FBO,targets[i]);
            glFramebufferTexture2D(FBO,COLOR,TEX,textures[i],0);
            if(glCheckFramebufferStatus(FBO)!=36053)throw new IOException("Incomplete bloom framebuffer");
        }
        width=w;height=h;
    }
    private void pass(int operation,int source,int target,int w,int h){
        glBindFramebuffer(FBO,target);
        glViewport(0,0,w,h);
        glBindTexture(TEX,source);
        glUniform1i(stage,operation);
        glDrawArrays(4,0,3);
    }

    void draw(RenderTarget rt,float strength)throws IOException{filter(rt,strength,false);}
    private void filter(RenderTarget rt,float strength,boolean early)throws IOException{
        int preparedScene=earlyScene;
        earlyScene=0; // consume once, even on unsupported alternate targets
        int w=rt.f_83915_,h=rt.f_83916_,main=rt.f_83920_;
        if(strength<=0||w<32||h<32||main<=0||!PortalSurface.mainTarget(rt))return;
        // Don't take over an auxiliary render, stencil clip, or another mod's upload.
        if(glIsEnabled(3089)||glIsEnabled(2960)||glGetInteger(34854)!=0||glGetInteger(35055)!=0)return;
        glGetIntegerv(2978,viewport);
        if(viewport[0]!=0||viewport[1]!=0||viewport[2]!=w||viewport[3]!=h)return;
        if(glGetFramebufferAttachmentParameteri(FBO,COLOR,36048)!=5890)return;
        int scene=glGetFramebufferAttachmentParameteri(FBO,COLOR,36049);
        if(scene<=0)return;
        boolean combine=!early&&preparedScene==scene&&earlyTarget==main&&width==w&&height==h;
        try(var state=new PortalSurface.State()){
            glActiveTexture(33984);
            int sampler=GL.getCapabilities().OpenGL33?glGetInteger(35097):0;
            try{
                if(sampler!=0)glBindSampler(0,0);
                prepare(w,h);
                glUseProgram(program);glBindVertexArray(vao);
                glDisable(2929);glDepthMask(false);glDisable(2884);glDisable(BLEND);
                glUniform1f(gain,strength);
                // Zap-like particles may write depth or tint the colour beneath
                // their transparent quad. Keep the brighter contribution per
                // RGB channel without double-counting steady lamps.
                if(combine){
                    glEnable(BLEND);glBlendEquationSeparate(32776,32776); // GL_MAX
                    glBlendFuncSeparate(1,1,1,1);
                }
                pass(0,scene,targets[0],size(w,0),size(h,0));
                if(early){
                    earlyScene=scene;earlyTarget=main;
                    return;
                }
                glDisable(BLEND);
                // Each pass samples only the preceding texture, never the active attachment.
                for(int i=1;i<levels;i++)
                    pass(1,textures[i-1],targets[i],size(w,i),size(h,i));
                glEnable(BLEND);glBlendEquationSeparate(32774,32774);
                glBlendFuncSeparate(1,1,0,1);
                for(int i=levels-2;i>=0;i--)
                    pass(i==0?3:2,textures[i+1],targets[i],size(w,i),size(h,i));
                // Screen blend. Preserve both the original level detail and destination alpha.
                glBlendFuncSeparate(775,1,0,1);
                pass(4,textures[0],main,w,h);
            }finally{
                if(sampler!=0)glBindSampler(0,sampler);
                glBindFramebuffer(FBO,main);
                glViewport(0,0,w,h);
            }
        }
    }
    private void releaseLayers(){
        for(int i=0;i<levels;i++){
            if(targets[i]!=0)glDeleteFramebuffers(targets[i]);
            if(textures[i]!=0)glDeleteTextures(textures[i]);
            textures[i]=targets[i]=0;
        }
        levels=width=height=earlyScene=earlyTarget=0;
    }
    @Override public void close(){
        releaseLayers();
        if(vao!=0)glDeleteVertexArrays(vao);
        if(program!=0)glDeleteProgram(program);
        vao=program=0;
    }
}
