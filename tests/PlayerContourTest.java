package io.embercrypt.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import static io.embercrypt.client.BloomTest.check;
import static org.lwjgl.opengl.GL33C.*;

public final class PlayerContourTest {
    private static final float[] IDENTITY={1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1};
    private static void quad(VertexConsumer sink,float x){
        for(int i=0;i<4;i++){
            int u=i==1||i==2?1:0,v=i>>1;
            sink.m_5483_(x+.1*u,-.3+.6*v,.1).m_7421_(u,v).m_5752_();
        }
    }
    private static PlayerRenderer renderer(int quads){
        return new PlayerRenderer(){
            @Override public PlayerModel<AbstractClientPlayer> m_7200_(){
                return new PlayerModel<>(){
                    @Override public void m_7695_(PoseStack pose,VertexConsumer sink,int light,int overlay,float r,float g,float b,float a){
                        for(int i=0;i<quads;i++)quad(sink,-.05f);
                    }
                };
            }
        };
    }
    private static void capture(PlayerRenderer renderer,AbstractClientPlayer entity){
        PlayerContour.capture(renderer,entity,new PoseStack(),0);
    }
    private static void flush(){
        DepthCue.render(new RenderLevelStageEvent(){
            @Override public Stage getStage(){return Stage.AFTER_ENTITIES;}
        });
    }
    private static void stages(){
        var mc=Minecraft.m_91087_();
        var actor=mc.f_91074_=new LocalPlayer();
        var other=new LocalPlayer();
        var normal=renderer(72);
        var slim=renderer(25);
        BloomTest.target(1280,720);BloomTest.start();glDepthFunc(515);
        var before=Map.copyOf(state);var flags=Set.copyOf(enabled);int[] vp=viewport.clone();
        capture(normal,actor);flush();
        PlayerContour.begin(actor);capture(normal,other);flush();
        PlayerContour.begin(actor);flush();capture(normal,actor);
        var invisible=new LocalPlayer(){public boolean m_20145_(){return true;}};
        var spectator=new LocalPlayer(){public boolean m_5833_(){return true;}};
        PlayerContour.begin(invisible);capture(normal,invisible);flush();
        PlayerContour.begin(spectator);capture(normal,spectator);flush();
        check(draws==0&&live.isEmpty(),"no inventory, remote, cancelled, invisible or spectator outlines");
        PlayerContour.begin(actor);capture(slim,other);capture(normal,actor);capture(slim,actor);
        check(draws==4,"silhouette submitted before equipment");
        flush();flush();
        check(draws==4&&clears==1&&maskAllocations==1,"three batches and a single edge pass");
        check(contourVertices==288&&contourUV==288,"only local posed vertices and UVs");
        check(before.equals(state)&&flags.equals(enabled)&&Arrays.equals(viewport,vp),"restore render state");
        PlayerContour.begin(actor);capture(slim,actor);flush();
        check(draws==7&&contourVertices==388&&contourUV==388&&maskAllocations==1,"reuse with different body and partial batch");
        PlayerContour.begin(actor);PlayerContour.begin(null);capture(normal,actor);flush();
        check(draws==7&&depthCopies==0&&colourCopies==0,"no stale mesh or framebuffer copies");
        DepthCue.logout(null);
        check(live.isEmpty()&&attachments.isEmpty(),"clean up across sessions");
    }
    private static void reject()throws Exception{
        var mesh=new PlayerContour.Mesh();
        mesh.begin(1280,720,IDENTITY);
        quad(mesh,2);check(!mesh.finish(),"out of view");
        mesh.begin(1280,720,IDENTITY);
        quad(mesh,Float.NaN);check(!mesh.finish(),"malformed vertex");
        mesh.begin(1280,720,IDENTITY);
        for(int i=0;i<=PlayerContour.Mesh.LIMIT/4;i++)quad(mesh,0);
        check(!mesh.finish(),"oversized model");
        mesh.begin(1280,720,IDENTITY);quad(mesh,0);check(mesh.finish(),"recover after bad frames");
        try(var pass=new PlayerContour.Mask()){
            glEnable(3089);check(!pass.draw(mesh,22),"foreign scissor");glDisable(3089);
            glBindFramebuffer(36160,92);check(!pass.draw(mesh,22),"foreign target");
            glBindFramebuffer(36160,17);
            var before=Map.copyOf(state);var flags=Set.copyOf(enabled);int[] vp=viewport.clone();
            failAt=5;boolean failed=false;
            try{pass.draw(mesh,22);}catch(IllegalStateException expected){failed=true;}finally{failAt=0;}
            check(failed&&before.equals(state)&&flags.equals(enabled)&&Arrays.equals(viewport,vp),"failure rollback");
        }
        check(live.isEmpty()&&attachments.isEmpty(),"failed mask released");
    }
    public static void main(String[] args)throws Exception{
        stages();reject();
        System.out.println("Pass: posed player skin, UVs, local capture, bounded mask, no screen copies, GL state and cleanup.");
    }
}
