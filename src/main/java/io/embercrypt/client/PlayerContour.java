package io.embercrypt.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL;
import static org.lwjgl.opengl.GL33C.*;

/**
 * Render the posed local skin while its renderer owns the model transforms.
 * Test only the front skin against the opaque scene, before any of the
 * player's equipment draws. No scene copies, readbacks or recursive renders.
 */
public final class PlayerContour {
    private static final System.Logger LOG=System.getLogger("embercrypt.contour");
    private static final Mask MASK=new Mask();
    private static final Mesh MESH=new Mesh();
    private static AbstractClientPlayer armed;
    private static boolean failed;

    private PlayerContour(){}
    static void begin(AbstractClientPlayer local){armed=failed?null:local;}
    static void finish(){armed=null;}
    static void release(){finish();MASK.close();}
    static void reset(){release();failed=false;}

    public static void capture(PlayerRenderer renderer,LivingEntity entity,PoseStack pose,int packed){
        if(armed==null||entity!=armed)return;
        var actor=armed;
        armed=null;
        try{
            if(actor.m_20145_()||actor.m_5833_()||!actor.m_6084_())return;
            var mc=Minecraft.m_91087_();
            var rt=mc.m_91385_();
            if(!PortalSurface.mainTarget(rt)||rt.f_83915_<=0||rt.f_83916_<=0)return;
            var transform=new Matrix4f(RenderSystem.getProjectionMatrix()).mul(RenderSystem.getModelViewMatrix());
            MESH.begin(rt.f_83915_,rt.f_83916_,transform.get(MESH.matrix));
            // Use a separate pose stack so custom renderers cannot leave the
            // main stack unbalanced if they reject this vertex consumer.
            var copy=new PoseStack();
            copy.m_85850_().m_252922_().set(pose.m_85850_().m_252922_());
            renderer.m_7200_().m_7695_(copy,MESH,packed,0,1,1,1,1);
            if(!MESH.finish())return;
            var texture=mc.m_91097_().m_118506_(renderer.m_5478_(actor));
            if(texture!=null)MASK.draw(MESH,texture.m_117963_());
        }catch(IOException|RuntimeException|LinkageError ex){
            failed=true;
            release();
            LOG.log(System.Logger.Level.WARNING,"Unable to draw player outline. Terrain lighting remains enabled.",ex);
        }
    }

    /** Vanilla skin geometry is ~288 vertices. Drop an incompatible or
     * oversized custom model intact instead of outlining a partial mesh. */
    static final class Mesh implements VertexConsumer {
        static final int LIMIT=2048;
        private static FloatBuffer buffer(int n){
            return ByteBuffer.allocateDirect(n*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        }
        private final FloatBuffer vertices=buffer(LIMIT*4),uv=buffer(LIMIT*2);
        private final float[] matrix=new float[16];
        private float x,y,z,u,v,left,top,right,bottom;
        private boolean invalid;
        int width,height,count;
        void begin(int w,int h,float[] projection){
            if(projection!=matrix)System.arraycopy(projection,0,matrix,0,16);
            vertices.clear();uv.clear();count=0;invalid=false;
            width=w;height=h;left=top=Float.POSITIVE_INFINITY;right=bottom=Float.NEGATIVE_INFINITY;
        }
        boolean finish(){
            if(invalid||count==0||count%4!=0||right<=0||bottom<=0||left>=width||top>=height)return false;
            left=(float)Math.floor(left)-2;top=(float)Math.floor(top)-2;
            right=(float)Math.ceil(right)+2;bottom=(float)Math.ceil(bottom)+2;
            return right>left&&bottom>top;
        }
        @Override public VertexConsumer m_5483_(double x,double y,double z){
            this.x=(float)x;this.y=(float)y;this.z=(float)z;return this;
        }
        @Override public VertexConsumer m_7421_(float u,float v){this.u=u;this.v=v;return this;}
        @Override public void m_5752_(){
            if(invalid||count>=LIMIT){invalid=true;return;}
            float[] m=matrix;
            float w=m[3]*x+m[7]*y+m[11]*z+m[15];
            float px=((m[0]*x+m[4]*y+m[8]*z+m[12])/w+1)*.5f*width;
            float py=((m[1]*x+m[5]*y+m[9]*z+m[13])/w+1)*.5f*height;
            float depth=(m[2]*x+m[6]*y+m[10]*z+m[14])/w;
            if(!(w>0)||!Float.isFinite(px+py+depth+u+v)){invalid=true;return;}
            left=Math.min(left,px);top=Math.min(top,py);
            right=Math.max(right,px);bottom=Math.max(bottom,py);
            vertices.put(px).put(py).put(depth).put(1f);
            uv.put(u).put(v);
            count++;
        }
        @Override public VertexConsumer m_6122_(int r,int g,int b,int a){return this;}
        @Override public VertexConsumer m_7122_(int u,int v){return this;}
        @Override public VertexConsumer m_7120_(int u,int v){return this;}
        @Override public VertexConsumer m_5601_(float a,float b,float c){return this;}
        @Override public void m_7404_(int r,int g,int b,int a){}
        @Override public void m_141991_(){}
    }

    static final class Mask implements AutoCloseable {
        private static final int LIMIT=256,TEX=3553,FBO=36160;
        private static final float[] CLEAR={1,1,1,1};
        private final int[] viewport=new int[4];
        private int vao,depth,target,body,edge,vertices,uv,crop,rect,view;

        private void prepare()throws IOException{
            if(body!=0)return;
            body=PortalSurface.link(PortalSurface.resource("silhouette.vert"),PortalSurface.resource("silhouette.frag"));
            edge=PortalSurface.link(PortalSurface.resource("contour.vert"),PortalSurface.resource("contour.frag"));
            glUseProgram(body);
            vertices=glGetUniformLocation(body,"Points[0]");
            uv=glGetUniformLocation(body,"Coords[0]");
            crop=glGetUniformLocation(body,"Crop");
            glUniform1i(glGetUniformLocation(body,"Skin"),0);
            glUseProgram(edge);
            rect=glGetUniformLocation(edge,"Rect");
            view=glGetUniformLocation(edge,"View");
            glUniform1i(glGetUniformLocation(edge,"Front"),0);
            vao=glGenVertexArrays();depth=glGenTextures();target=glGenFramebuffers();
            if(vao==0||depth==0||target==0)throw new IOException("No player mask");
            glBindTexture(TEX,depth);
            glTexParameteri(TEX,10241,9728);glTexParameteri(TEX,10240,9728);
            glTexParameteri(TEX,10242,33071);glTexParameteri(TEX,10243,33071);
            glTexImage2D(TEX,0,33190,LIMIT,LIMIT,0,6402,5125,0L);
            glBindFramebuffer(FBO,target);
            glDrawBuffer(0);glReadBuffer(0);
            glFramebufferTexture2D(FBO,36096,TEX,depth,0);
            if(glCheckFramebufferStatus(FBO)!=36053)throw new IOException("Incomplete player mask");
        }
        boolean draw(Mesh mesh,int texture)throws IOException{
            var rt=Minecraft.m_91087_().m_91385_();
            if(texture<=0||rt.f_83920_<=0||!rt.f_83919_||!PortalSurface.mainTarget(rt)||
                    rt.f_83915_!=mesh.width||rt.f_83916_!=mesh.height||
                    glIsEnabled(3089)||glIsEnabled(2960)||glGetInteger(35055)!=0||
                    glGetFramebufferAttachmentParameteri(36009,36096,36048)==0)return false;
            glGetIntegerv(2978,viewport);
            if(viewport[0]!=0||viewport[1]!=0||viewport[2]!=mesh.width||viewport[3]!=mesh.height)return false;
            int w=(int)(mesh.right-mesh.left),h=(int)(mesh.bottom-mesh.top);
            int mw=Math.min(w,LIMIT),mh=Math.min(h,LIMIT);
            if(mw<=0||mh<=0)return false;
            try(var state=new PortalSurface.State()){
                glActiveTexture(33984);
                int sampler=GL.getCapabilities().OpenGL33?glGetInteger(35097):0;
                int func=glGetInteger(2932);
                try{
                    if(sampler!=0)glBindSampler(0,0);
                    prepare();
                    glBindFramebuffer(FBO,target);glViewport(0,0,mw,mh);
                    glDisable(2884);glDisable(3042);glEnable(2929);glDepthMask(true);glDepthFunc(513);
                    glClearBufferfv(6145,0,CLEAR);
                    glBindVertexArray(vao);
                    glUseProgram(body);glBindTexture(TEX,texture);
                    glUniform4f(crop,mesh.left,mesh.top,w,h);
                    mesh.vertices.clear();mesh.uv.clear();
                    for(int i=0;i<mesh.count;i+=96){
                        int n=Math.min(mesh.count-i,96);
                        mesh.vertices.limit((i+n)*4).position(i*4);
                        mesh.uv.limit((i+n)*2).position(i*2);
                        glUniform4fv(vertices,mesh.vertices);
                        glUniform2fv(uv,mesh.uv);
                        glDrawArrays(4,0,n/4*6);
                    }
                    glBindFramebuffer(FBO,rt.f_83920_);glViewport(0,0,mesh.width,mesh.height);
                    glUseProgram(edge);glBindTexture(TEX,depth);
                    glUniform4f(rect,mesh.left,mesh.top,w,h);
                    glUniform4f(view,mesh.width,mesh.height,mw,mh);
                    glDepthFunc(516);glDepthMask(false);
                    glEnable(3042);glBlendEquationSeparate(32774,32774);glBlendFuncSeparate(1,771,0,1);
                    glDrawArrays(4,0,6);
                }finally{
                    glBindFramebuffer(FBO,rt.f_83920_);glViewport(0,0,mesh.width,mesh.height);
                    glDepthFunc(func);
                    if(sampler!=0)glBindSampler(0,sampler);
                }
            }
            return true;
        }
        @Override public void close(){
            if(target!=0)glDeleteFramebuffers(target);
            if(depth!=0)glDeleteTextures(depth);
            if(vao!=0)glDeleteVertexArrays(vao);
            if(body!=0)glDeleteProgram(body);
            if(edge!=0)glDeleteProgram(edge);
            target=depth=vao=body=edge=0;
        }
    }
}
