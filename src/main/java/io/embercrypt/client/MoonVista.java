package io.embercrypt.client;

import io.embercrypt.Arena;
import io.embercrypt.Moon;
import io.embercrypt.Navigation.Camera;
import io.embercrypt.VaultNet;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static java.lang.Math.*;
import static org.lwjgl.opengl.GL33C.*;

/** The sea of stars sits behind the opaque city. No sky texture, scene copy,
 * entities, collision boxes or generated blocks are needed. */
@Mod.EventBusSubscriber(modid="embercrypt", value=Dist.CLIENT)
public final class MoonVista implements AutoCloseable {
    private static final MoonVista LIVE=new MoonVista();
    private static final System.Logger LOG=System.getLogger("embercrypt.vista");
    private static final double K=sqrt(.5),S=sin(toRadians(VaultView.PITCH)),C=cos(toRadians(VaultView.PITCH));
    private static boolean failed;
    private int program,vao,focus,view,columns,count,detail;
    private final int[] viewport=new int[4];

    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS)return;
        var mc=Minecraft.m_91087_();
        var f=VaultNet.frame();
        if(failed||!VaultView.active()||mc.f_91074_==null||f==null||f.room()<0||f.room()>=Arena.COUNT||
                !Moon.series(f.seed())||DepthCue.quality()==DepthCue.Quality.OFF){
            LIVE.close();return;
        }
        if(FloorTide.pauseEffects()||VaultView.ground()!=Arena.height(f.room())+1)return;
        try{
            LIVE.draw(e,f,VaultView.projection(),DepthCue.quality());
        }catch(IOException|RuntimeException|LinkageError ex){
            failed=true;
            LIVE.close();
            LOG.log(System.Logger.Level.WARNING,"Water city star field disabled for this session",ex);
        }
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent e){
        LIVE.close();failed=false;
    }

    // MoonCity's octagonal bed is solid at deck-2. Intersect the four view
    // corners with its top. A one-block margin covers the staircase boundary.
    static boolean coastVisible(Camera camera,int center,int deck){
        for(int sx=-1;sx<=1;sx+=2)for(int sy=-1;sy<=1;sy+=2){
            var corner=camera.ray(sx,sy,deck-1);
            double x=abs(corner.x()-.5),z=abs(corner.z()-center-.5);
            if(x>54||z>52||x+z>84)return true;
        }
        return false;
    }
    private void prepare()throws IOException{
        if(program!=0)return;
        program=PortalSurface.link(PortalSurface.resource("vista.vert"),PortalSurface.resource("vista.frag"));
        vao=glGenVertexArrays();
        if(vao==0)throw new IOException("Cannot allocate star field VAO");
        focus=glGetUniformLocation(program,"Focus");
        view=glGetUniformLocation(program,"View");
        columns=glGetUniformLocation(program,"Columns");
        count=glGetUniformLocation(program,"CellCount");
        detail=glGetUniformLocation(program,"Detail");
    }
    // Lattice spacing 17, jitter + bob + largest orbit < 12 blocks.
    static int cells(double half){return (int)ceil((half+12)*2/17)+1;}
    boolean draw(RenderLevelStageEvent event,VaultNet.Frame f,Camera camera,DepthCue.Quality quality)throws IOException{
        if(camera==null||quality==DepthCue.Quality.OFF)return false;
        int center=f.origin()+f.atlas().node(Moon.BOSS).z(),deck=Arena.height(f.room());
        if(!coastVisible(camera,center,deck))return false;
        var mc=Minecraft.m_91087_();
        var rt=mc.m_91385_();
        if(rt.f_83920_<=0||!rt.f_83919_||!PortalSurface.mainTarget(rt)||glIsEnabled(3089)||glIsEnabled(2960)
                ||glGetFramebufferAttachmentParameteri(36009,36096,36048)==0)return false;
        glGetIntegerv(2978,viewport);
        if(viewport[0]!=0||viewport[1]!=0||viewport[2]!=rt.f_83915_||viewport[3]!=rt.f_83916_)return false;
        // Subtract the multiplayer origin before narrowing to float.
        double x=camera.x()-.5,z=camera.z()-center-.5,y=camera.y()-deck;
        double h=camera.halfHeight(),w=h*camera.aspect();
        int level=quality==DepthCue.Quality.LOW?0:quality==DepthCue.Quality.HIGH?2:1;
        int nx=cells(w),n=nx*cells(h);
        try(var state=new PortalSurface.State()){
            int depth=glGetInteger(2932);
            try{
                prepare();
                glUseProgram(program);glBindVertexArray(vao);
                glUniform3f(focus,(float)(K*(x-z)),(float)(C*y-K*S*(x+z)),
                        (floorMod(mc.f_91073_.m_46467_(),2560)+event.getPartialTick())*(float)(2*PI/2560));
                glUniform3f(view,(float)w,(float)h,f.room()/3);
                glUniform1i(columns,nx);glUniform1i(count,n);glUniform1i(detail,level);
                // Equal to the cleared far plane. Transparent geometry, entities
                // and particles are drawn later with their original depth.
                glDisable(2884);glEnable(2929);glDepthFunc(514);glDepthMask(false);
                glEnable(3042);glBlendEquationSeparate(32774,32774);glBlendFuncSeparate(1,771,0,1);
                glDrawArrays(4,0,3+(level==0?0:n*6*level));
            }finally{glDepthFunc(depth);}
        }
        return true;
    }
    @Override public void close(){
        if(vao!=0)glDeleteVertexArrays(vao);
        if(program!=0)glDeleteProgram(program);
        vao=program=0;
    }
}
