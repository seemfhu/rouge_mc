package io.embercrypt.client;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import static org.lwjgl.opengl.GL33C.*;

/** Fixed-view world geometry. No framebuffer readback or full-screen postprocess. */
@Mod.EventBusSubscriber(modid="embercrypt",value=Dist.CLIENT)
public final class EncoreRender {
    private static final String ROOT="/assets/embercrypt/encore/";
    private static EncoreRender holder;
    private static boolean failed;
    private final EncoreMesh mesh=new EncoreMesh(24000);
    private final float[] matrix=new float[16];
    private int program,vao,buffer,texture,mvp,camera,show,player;
    private static byte[] resource(String path)throws IOException{
        try(InputStream in=EncoreRender.class.getResourceAsStream(ROOT+path)){
            if(in==null)throw new FileNotFoundException(path);
            return in.readAllBytes();
        }
    }
    private void attach(int type,String path)throws IOException{
        int id=glCreateShader(type);
        try{
            glShaderSource(id,new String(resource(path),StandardCharsets.UTF_8));
            glCompileShader(id);
            if(glGetShaderi(id,35713)==0)throw new IOException(path+" "+glGetShaderInfoLog(id));
            glAttachShader(program,id);
        }finally{glDeleteShader(id);}
    }
    private void setup()throws IOException{
        program=glCreateProgram();
        attach(35633,"scene.vert");attach(35632,"scene.frag");
        glBindAttribLocation(program,0,"Position");
        glBindAttribLocation(program,1,"Colour");
        glBindAttribLocation(program,2,"Kind");
        glLinkProgram(program);
        if(glGetProgrami(program,35714)==0)throw new IOException(glGetProgramInfoLog(program));
        glUseProgram(program);
        mvp=glGetUniformLocation(program,"MVP");camera=glGetUniformLocation(program,"Camera");
        show=glGetUniformLocation(program,"Show");player=glGetUniformLocation(program,"Player");
        glUniform1i(glGetUniformLocation(program,"Bake"),0);
        vao=glGenVertexArrays();glBindVertexArray(vao);
        buffer=glGenBuffers();glBindBuffer(34962,buffer);
        for(int i=0;i<3;i++)glEnableVertexAttribArray(i);
        glVertexAttribPointer(0,3,5126,false,32,0L);
        glVertexAttribPointer(1,4,5126,false,32,12L);
        glVertexAttribPointer(2,1,5126,false,32,28L);
        texture=glGenTextures();glBindTexture(3553,texture);
        glTexParameteri(3553,10241,9729);glTexParameteri(3553,10240,9729);
        glTexParameteri(3553,10242,33071);glTexParameteri(3553,10243,33071);
        byte[] data=resource("stage.rgba");
        if(data.length!=512*512*4)throw new IOException("Invalid stage bake");
        ByteBuffer rgba=ByteBuffer.allocateDirect(data.length);
        rgba.put(data).flip();
        int row=glGetInteger(3314),rows=glGetInteger(3315),pixels=glGetInteger(3316),align=glGetInteger(3317);
        try{
            glPixelStorei(3314,0);glPixelStorei(3315,0);glPixelStorei(3316,0);glPixelStorei(3317,4);
            glTexImage2D(3553,0,32856,512,512,0,6408,5121,rgba);
        }finally{
            glPixelStorei(3314,row);glPixelStorei(3315,rows);glPixelStorei(3316,pixels);glPixelStorei(3317,align);
        }
    }
    private void close(){
        if(program!=0)glDeleteProgram(program);
        if(vao!=0)glDeleteVertexArrays(vao);
        if(buffer!=0)glDeleteBuffers(buffer);
        if(texture!=0)glDeleteTextures(texture);
    }
    private void submit(){
        FloatBuffer buf=mesh.vertices;
        buf.flip();
        if(buf.hasRemaining()){
            glBufferData(34962,buf,35040);
            glDrawArrays(4,0,buf.remaining()/8);
        }
        buf.clear();
    }
    private static void set(int key,boolean value){if(value)glEnable(key);else glDisable(key);}
    private void draw(RenderLevelStageEvent ev)throws IOException{
        int prev=glGetInteger(35725),array=glGetInteger(34229),vbo=glGetInteger(34964),active=glGetInteger(34016);
        int depth=glGetInteger(2932),sr=glGetInteger(32969),dr=glGetInteger(32968),sa=glGetInteger(32971),da=glGetInteger(32970);
        int eq=glGetInteger(32777),eqA=glGetInteger(34877);
        boolean mask=glGetBoolean(2930),test=glIsEnabled(2929),blend=glIsEnabled(3042),cull=glIsEnabled(2884);
        glActiveTexture(33984);
        int tex=glGetInteger(32873);
        try{
            if(program==0)setup();
            glBindTexture(3553,texture);
            glUseProgram(program);glBindVertexArray(vao);glBindBuffer(34962,buffer);
            glEnable(2929);glDepthFunc(515);glDepthMask(true);glDisable(2884);glDisable(3042);
            Vec3 eye=ev.getCamera().m_90583_();
            new Matrix4f(ev.getProjectionMatrix()).mul(ev.getPoseStack().m_85850_().m_252922_()).get(matrix);
            glUniformMatrix4fv(mvp,false,matrix);
            glUniform3f(camera,(float)eye.f_82479_,(float)eye.f_82480_,(float)eye.f_82481_);
            var p=Minecraft.m_91087_().f_91074_.m_20318_(ev.getPartialTick());
            float t=(EncoreView.ticks<0?0:(EncoreView.ticks+ev.getPartialTick())*.05f);
            float elapsed=(Minecraft.m_91087_().f_91073_.m_46467_()%24000+ev.getPartialTick())*.05f;
            float beat=Math.max(0,(t-4.4f)*1.35f);
            float power=.12f+(float)EncoreView.ease((t-4.2f)*4)*(.73f+.15f*(float)Math.cos(beat*Math.PI*2));
            glUniform4f(show,elapsed,beat,power,EncoreView.light?1:0);
            glUniform4f(player,(float)p.f_82479_,(float)p.f_82481_,
                EncoreView.walking?(float)EncoreView.targetX:999,(float)EncoreView.targetZ);
            float aspect=VaultView.aspect(),h=EncoreView.height(aspect),w=h*aspect;
            float fx=(float)EncoreView.focusX,fz=(float)EncoreView.focusZ;
            boolean north=fz-h*.86f<4, audience=Math.abs(fx)+w*.5f>42;
            mesh.solid(beat,power,north);
            submit();
            glDepthMask(false);glEnable(3042);glBlendEquationSeparate(32774,32774);
            glBlendFuncSeparate(770,771,0,1);
            mesh.soft(elapsed,fx,fz,w,h,EncoreView.light);
            submit();
            glBlendFuncSeparate(770,1,0,1);
            mesh.lights(beat,power,north,audience);
            submit();
        }finally{
            glBlendEquationSeparate(eq,eqA);glBlendFuncSeparate(sr,dr,sa,da);
            set(2929,test);glDepthFunc(depth);glDepthMask(mask);
            set(3042,blend);set(2884,cull);
            glBindTexture(3553,tex);glActiveTexture(active);
            glBindVertexArray(array);glBindBuffer(34962,vbo);glUseProgram(prev);
        }
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent ev){
        if(ev.getStage()!=RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS)return;
        if(!EncoreView.active()){
            if(holder!=null){holder.close();holder=null;}
            failed=false;return;
        }
        if(failed||Minecraft.m_91087_().f_91074_==null)return;
        try{
            if(holder==null)holder=new EncoreRender();
            holder.draw(ev);
        }catch(IOException|RuntimeException|LinkageError e){
            failed=true;
            if(holder!=null){holder.close();holder=null;}
            System.err.println("[EmberCrypt] Encore visuals disabled for this visit: "+e);
        }
    }
}
