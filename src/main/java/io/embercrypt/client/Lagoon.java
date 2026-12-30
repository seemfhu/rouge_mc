package io.embercrypt.client;

import com.mojang.blaze3d.systems.RenderSystem;
import io.embercrypt.*;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL;
import static io.embercrypt.client.LagoonMap.*;
import static org.lwjgl.opengl.GL33C.*;

/** Draw after terrain translucency but before spell particles write depth.
 * Renderers that omit the early hook can still use the final scene target. */
@Mod.EventBusSubscriber(modid="embercrypt",value=Dist.CLIENT)
public final class Lagoon implements AutoCloseable {
    private static final System.Logger LOG=System.getLogger("embercrypt.water");
    private static final Lagoon WATER=new Lagoon();
    private static final int TEX=3553;
    private static boolean failed,painted;
    private static Mode mode;
    enum Mode {
        SOFT("柔和",.86f), CLEAR("明澈",1.27f), OFF("关闭",0);
        final String label;
        final float strength;
        Mode(String label,float strength){this.label=label;this.strength=strength;}
    }
    private static Path file(){return FMLPaths.CONFIGDIR.get().resolve("embercrypt-water.txt");}
    static Mode setting(){
        if(mode==null){
            mode=Mode.SOFT;
            try{
                if(Files.isRegularFile(file()))
                    mode=Mode.valueOf(Files.readString(file()).strip().toUpperCase(Locale.ROOT));
            }catch(IllegalArgumentException|IOException|SecurityException ignored){}
        }
        return mode;
    }
    static void toggle(){
        mode=failed?Mode.OFF:Mode.values()[(setting().ordinal()+1)%Mode.values().length];
        failed=false;
        String note="水面倒影 · "+mode.label;
        try{
            Files.createDirectories(file().getParent());
            Files.writeString(file(),mode.name().toLowerCase(Locale.ROOT)+"\n");
        }catch(IOException|SecurityException ex){note+=" · 仅本次生效";}
        Minecraft.m_91087_().f_91074_.m_5661_(Component.m_237113_(note),true);
    }
    @SubscribeEvent(priority=EventPriority.HIGH)
    public static void render(RenderLevelStageEvent event){
        var stage=event.getStage();
        if(stage==RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS){painted=false;return;}
        boolean early=stage==RenderLevelStageEvent.Stage.AFTER_TRIPWIRE_BLOCKS;
        if(!early&&stage!=RenderLevelStageEvent.Stage.AFTER_LEVEL)return;
        boolean done=painted;painted=false;
        if(!early&&done)return;
        var mc=Minecraft.m_91087_();
        var f=VaultNet.frame();
        if(!VaultView.active()||mc.f_91074_==null||f==null||f.room()<0||f.room()>=Arena.COUNT||
                !Moon.city(f.atlas())||failed||setting()==Mode.OFF){
            WATER.close();
            return;
        }
        if(FloorTide.pauseEffects()||VaultView.ground()!=Arena.height(f.room())+1)return;
        try{
            painted=WATER.draw(event,f,mode.strength)&&early;
        }catch(IOException|RuntimeException|LinkageError ex){
            failed=true;
            WATER.close();
            LOG.log(System.Logger.Level.WARNING,"Water reflections disabled. Shift+F9 to turn off, then retry.",ex);
        }
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){
        WATER.close();failed=painted=false;mode=null;
    }

    private int program,vao,texture,camera,base,tiles,time,gain;
    private final float[] transform=new float[16],rects=new float[96*4];
    private final int[] viewport=new int[4];
    private record Layout(int seed,int tier,int gates){}
    private Layout installed,pending;
    private CompletableFuture<ByteBuffer> baking;
    private int center,deck;
    private record Tile(BlockPos probe,int x,int z,int depth){}
    private Tile[] grid;

    private void prepare()throws IOException{
        if(program!=0)return;
        program=PortalSurface.link(PortalSurface.resource("lagoon.vert"),PortalSurface.resource("lagoon.frag"));
        vao=glGenVertexArrays();texture=glGenTextures();
        if(vao==0||texture==0)throw new IOException("Cannot allocate water reflection");
        glUseProgram(program);
        camera=glGetUniformLocation(program,"Camera");base=glGetUniformLocation(program,"Base");
        time=glGetUniformLocation(program,"Time");gain=glGetUniformLocation(program,"Strength");
        tiles=glGetUniformLocation(program,"Tiles[0]");
        glUniform1i(glGetUniformLocation(program,"Mirror"),0);
        glBindTexture(TEX,texture);
        glTexParameteri(TEX,10241,9729);glTexParameteri(TEX,10240,9729);
        glTexParameteri(TEX,10242,33071);glTexParameteri(TEX,10243,33071);
    }
    // Account for expeditions which do not start on a chunk boundary. One
    // draw covers the loaded sections, testing at most 8 x 9 section positions.
    private int visible(Minecraft mc,int cz,int y){
        if(grid==null||center!=cz||deck!=y){
            center=cz;deck=y;
            var pieces=new java.util.ArrayList<Tile>();
            for(int z=-HALF;z<HALF;){
                int h=Math.min(HALF-z,16-((cz+z)&15));
                for(int x=-HALF;x<HALF;x+=16)
                    pieces.add(new Tile(new BlockPos(x,y-1,cz+z),x,z,h));
                z+=h;
            }
            grid=pieces.toArray(Tile[]::new);
        }
        int n=0;
        var focus=VaultView.projection();
        for(var tile:grid){
            if(focus!=null){
                var at=focus.project(tile.x+8,y+SURFACE,center+tile.z+tile.depth*.5);
                // Half a chunk diagonal, conservatively rounded up on either axis.
                if((Math.abs(at.x())-1)*focus.halfHeight()*focus.aspect()>11.4||
                        (Math.abs(at.z())-1)*focus.halfHeight()>11.4)continue;
            }
            if(!mc.f_91073_.m_46805_(tile.probe)||!mc.f_91060_.m_202430_(tile.probe))continue;
            rects[n++]=tile.x;rects[n++]=tile.z;rects[n++]=16;rects[n++]=tile.depth;
        }
        return n/4;
    }
    boolean draw(RenderLevelStageEvent event,VaultNet.Frame f,float strength)throws IOException{
        var mc=Minecraft.m_91087_();
        var rt=mc.m_91385_();
        if(strength<=0||rt.f_83920_<=0||!rt.f_83919_||!PortalSurface.mainTarget(rt)||
                glIsEnabled(3089)||glIsEnabled(2960)||glGetInteger(34854)!=0||glGetInteger(35055)!=0||
                glGetFramebufferAttachmentParameteri(36009,36096,36048)==0)return false;
        glGetIntegerv(2978,viewport);
        if(viewport[0]!=0||viewport[1]!=0||viewport[2]!=rt.f_83915_||viewport[3]!=rt.f_83916_)return false;
        var atlas=f.atlas();
        var key=new Layout(atlas.seed(),atlas.tier(),gates(f.visited()));
        boolean ready=key.equals(installed);
        if(ready&&baking!=null){
            baking.cancel(false);baking=null;pending=null;
        }
        if(!ready&&!key.equals(pending)){
            if(baking!=null)baking.cancel(false);
            pending=key;
            baking=CompletableFuture.supplyAsync(()->bake(atlas,key.gates));
        }
        boolean update=!ready&&baking.isDone();
        // While a bridge is rising, retain the old water under it. The depth
        // buffer clips the new stone immediately. Never show a previous floor.
        if(!ready&&!update&&(installed==null||installed.seed!=key.seed||installed.tier!=key.tier))return false;
        int count=visible(mc,f.origin()+atlas.node(Moon.BOSS).z(),Arena.height(f.room()));
        if(count==0)return false;
        var eye=event.getCamera().m_90583_();
        var view=new Matrix4f(RenderSystem.getInverseViewRotationMatrix()).invert();
        new Matrix4f(event.getProjectionMatrix()).mul(view).get(transform);
        try(var state=new PortalSurface.State()){
            glActiveTexture(33984);
            int sampler=GL.getCapabilities().OpenGL33?glGetInteger(35097):0;
            int depth=glGetInteger(2932);
            try{
                if(sampler!=0)glBindSampler(0,0);
                prepare();
                glBindTexture(TEX,texture);
                if(update){
                    PortalSurface.uploadRGBA(SIZE,baking.join());installed=key;pending=null;baking=null;
                }
                glUseProgram(program);glBindVertexArray(vao);
                glUniformMatrix4fv(camera,false,transform);
                glUniform3f(base,(float)-eye.f_82479_,(float)(deck+SURFACE+.006-eye.f_82480_),
                        (float)(center-eye.f_82481_));
                glUniform1f(time,(Math.floorMod(mc.f_91073_.m_46467_(),2560)+event.getPartialTick())*.05f);
                glUniform1f(gain,strength);
                glDisable(2884);glEnable(2929);glDepthFunc(515);glDepthMask(false);
                glEnable(3042);glBlendEquationSeparate(32774,32774);glBlendFuncSeparate(770,771,0,1);
                glUniform4fv(tiles,rects);
                glDrawArrays(4,0,count*6);
            }finally{
                glDepthFunc(depth);
                if(sampler!=0)glBindSampler(0,sampler);
            }
        }
        return true;
    }
    @Override public void close(){
        if(baking!=null)baking.cancel(false);
        baking=null;installed=pending=null;grid=null;
        if(texture!=0)glDeleteTextures(texture);
        if(vao!=0)glDeleteVertexArrays(vao);
        if(program!=0)glDeleteProgram(program);
        program=vao=texture=0;
    }
}
