package io.embercrypt.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.lwjgl.opengl.GL33C.*;
import static io.embercrypt.VaultNet.PassageCue.*;

/** A single GPU-only departure capture and a short pass over the live destination.
 * Nothing is read back to the CPU or rendered recursively. Render thread only. */
final class PortalSurface implements AutoCloseable {
    private static final int TEX=3553, UNIT=33984, RGBA8=32856, DEPTH24=33190;
    private static final int DEPTH=2929,CULL=2884,BLEND=3042,ADD=32774;
    private static final int[] COLOURS={
        0xff99bf,0x79e7ff,0xff803b,0xd1a0ff,0xff4777,0x39efd2,0xffc14c,0xad8eff
    };
    private final int mode;
    private int program,vao,film,oldDepth,liveDepth;
    private int depthWidth,depthHeight;
    private boolean captured,depthDisabled,oldValid;
    private Basis source;
    private record Basis(float[] inverse,float[] forward,float x,float y,float z){
        static Basis at(RenderLevelStageEvent event,Vec3 feet,boolean saveProjection){
            var inv=new Matrix4f(RenderSystem.getInverseViewRotationMatrix())
                    .mul(new Matrix4f(event.getProjectionMatrix()).invert());
            var eye=event.getCamera().m_90583_();
            return new Basis(inv.get(new float[16]),saveProjection?inv.invert().get(new float[16]):null,
                (float)(eye.f_82479_-feet.f_82479_),
                (float)(eye.f_82480_-feet.f_82480_),(float)(eye.f_82481_-feet.f_82481_));
        }
        void bind(int matrix,int eye){
            glUniformMatrix4fv(matrix,false,inverse);
            glUniform3f(eye,x,y,z);
        }
    }

    PortalSurface(int mode){this.mode=mode;}
    static String resource(String file)throws IOException{
        try(var in=PortalSurface.class.getResourceAsStream("/assets/embercrypt/shaders/passage/"+file)){
            if(in==null)throw new IOException("Missing passage shader "+file);
            return new String(in.readAllBytes(),StandardCharsets.UTF_8);
        }
    }
    private static void attach(int program,int type,String source)throws IOException{
        int shader=glCreateShader(type);
        if(shader==0)throw new IOException("Shader unavailable");
        try{
            glShaderSource(shader,source);
            glCompileShader(shader);
            if(glGetShaderi(shader,35713)==0)throw new IOException(glGetShaderInfoLog(shader));
            glAttachShader(program,shader);
        }finally{glDeleteShader(shader);}
    }
    // Both passes use the same oversized triangle. The caller owns the returned program.
    static int link(String fragment)throws IOException{
        int program=glCreateProgram();
        if(program==0)throw new IOException("No shader program");
        boolean linked=false;
        try{
            attach(program,35633,resource("pass.vert"));
            attach(program,35632,fragment);
            glLinkProgram(program);
            if(glGetProgrami(program,35714)==0)throw new IOException(glGetProgramInfoLog(program));
            linked=true;
            return program;
        }finally{if(!linked)glDeleteProgram(program);}
    }
    private void prepare()throws IOException{
        if(program!=0)return;
        String fragment=resource("pass.frag");
        if(mode!=FLOOR){
            String library=mode==VICTORY?"#define RETURN 1\n":"#define MIST 1\n";
            library+=resource("clouds.glsl");
            if(mode==VICTORY)library+="\n"+resource("sea.glsl");
            fragment=fragment.replace("// @scene",library);
        }
        program=link(fragment);
        vao=glGenVertexArrays();
        if(vao==0)throw new IOException("No vertex array");
    }
    private static void use(int slot,int texture){
        glActiveTexture(UNIT+slot);
        glBindTexture(TEX,texture);
    }
    private static int texture(int slot)throws IOException{
        int id=glGenTextures();
        if(id==0)throw new IOException("No attachment");
        use(slot,id);
        glTexParameteri(TEX,10241,9728);
        glTexParameteri(TEX,10240,9728);
        glTexParameteri(TEX,10242,33071);
        glTexParameteri(TEX,10243,33071);
        return id;
    }
    private static boolean copy(RenderTarget rt,int format){
        glCopyTexImage2D(TEX,0,format,0,0,rt.f_83915_,rt.f_83916_,0);
        return glGetError()==0;
    }
    static boolean mainTarget(RenderTarget rt){
        return rt.f_83920_==glGetInteger(36010)&&rt.f_83920_==glGetInteger(36006)&&glGetInteger(32937)==0;
    }
    private boolean updateDepth(RenderTarget rt)throws IOException{
        if(depthDisabled)return false;
        if(liveDepth==0)liveDepth=texture(2);
        use(2,liveDepth);
        if(depthWidth!=rt.f_83915_||depthHeight!=rt.f_83916_){
            depthWidth=rt.f_83915_;depthHeight=rt.f_83916_;
            depthDisabled=!copy(rt,DEPTH24);
        }else{
            glCopyTexSubImage2D(TEX,0,0,0,0,0,depthWidth,depthHeight);
            depthDisabled=glGetError()!=0;
        }
        return !depthDisabled;
    }
    private int u(String name){return glGetUniformLocation(program,name);}
    void draw(RenderLevelStageEvent event,float age,float reveal,Vec3 feet,int room)throws IOException{
        var rt=Minecraft.m_91087_().m_91385_();
        if(rt.f_83915_<=0||rt.f_83916_<=0)throw new IOException("No visible target");
        try(State state=new State()){
            prepare();
            boolean main=mainTarget(rt);
            boolean depth=event!=null&&feet!=null&&main&&rt.f_83919_&&rt.m_83980_()>0;
            if(mode==FLOOR&&!captured){
                if(!main||event==null||feet==null)throw new IOException("No departure colour attachment");
                film=texture(0);
                if(!copy(rt,RGBA8))throw new IOException("Departure capture failed");
                source=Basis.at(event,feet,true);
                if(depth){
                    oldDepth=texture(1);
                    oldValid=copy(rt,DEPTH24);
                }
                captured=true;
            }
            // While waiting for the server leave the live source untouched.
            if(mode==FLOOR&&reveal<0)return;
            glUseProgram(program);glBindVertexArray(vao);
            int mask=0;
            if(reveal>=0&&source!=null){
                source.bind(u("FromClip"),u("FromEye"));
                glUniformMatrix4fv(u("ToSource"),false,source.forward);
                if(oldValid)mask=1;
            }
            if(reveal>=0&&(mode==FLOOR||mode==VICTORY)&&event!=null&&feet!=null){
                Basis.at(event,feet,false).bind(u("ToClip"),u("ToEye"));
                if(depth&&updateDepth(rt))mask|=2;
            }
            use(0,film);use(1,oldDepth);use(2,liveDepth);
            glUniform1i(u("Before"),0);glUniform1i(u("OldZ"),1);glUniform1i(u("LiveZ"),2);
            glUniform1i(u("DepthMask"),mask);
            float aspect=rt.f_83915_/(float)rt.f_83916_;
            glUniform1f(u("Aspect"),aspect);
            glUniform1f(u("Age"),age);
            glUniform1f(u("Reveal"),reveal);
            float reach=VaultView.active()?VaultView.halfHeight()*(float)Math.hypot(aspect,1.63):30f;
            if(mode==FLOOR){
                var wake=FloorTide.Wake.at(feet,aspect);
                glUniform3f(u("Wake"),wake.x(),1-wake.y(),FloorTide.Wake.SQUASH);
                glUniform1f(u("Span"),wake.span());
                glUniform1f(u("Radius"),wake.radius(reveal));
                reach=wake.reach();
            }
            glUniform1f(u("Reach"),reach);
            int colour=mode==VICTORY?0xffc251:COLOURS[Math.floorMod(room/3,COLOURS.length)];
            glUniform3f(u("Tint"),(colour>>16)/255f,(colour>>8&255)/255f,(colour&255)/255f);
            glDisable(DEPTH);glDisable(CULL);glDepthMask(false);
            glEnable(BLEND);glBlendEquationSeparate(ADD,ADD);
            glBlendFuncSeparate(1,771,1,771);
            glDrawArrays(4,0,3);
        }
    }
    public void close(){
        if(film!=0)glDeleteTextures(film);
        if(oldDepth!=0)glDeleteTextures(oldDepth);
        if(liveDepth!=0)glDeleteTextures(liveDepth);
        if(vao!=0)glDeleteVertexArrays(vao);
        if(program!=0)glDeleteProgram(program);
        film=oldDepth=liveDepth=vao=program=0;
        source=null;captured=false;depthWidth=depthHeight=0;
    }

    /** Match the cached Blaze3D state even on a failed compile or copy. */
    static final class State implements AutoCloseable {
        final int shader=glGetInteger(35725),array=glGetInteger(34229),slot=glGetInteger(34016);
        final boolean depth=glIsEnabled(DEPTH),cull=glIsEnabled(CULL),blend=glIsEnabled(BLEND),
            write=glGetBoolean(2930);
        final int sr=glGetInteger(32969),dr=glGetInteger(32968),sa=glGetInteger(32971),da=glGetInteger(32970),
            eq=glGetInteger(32777),alpha=glGetInteger(34877);
        final int[] textures=new int[3];
        State(){
            for(int i=0;i<3;i++){
                glActiveTexture(UNIT+i);
                textures[i]=glGetInteger(32873);
            }
            glActiveTexture(slot);
        }
        private void flag(int key,boolean on){if(on)glEnable(key);else glDisable(key);}
        public void close(){
            for(int i=0;i<3;i++)use(i,textures[i]);
            glActiveTexture(slot);
            glUseProgram(shader);glBindVertexArray(array);
            glDepthMask(write);
            glBlendFuncSeparate(sr,dr,sa,da);glBlendEquationSeparate(eq,alpha);
            flag(DEPTH,depth);flag(CULL,cull);flag(BLEND,blend);
        }
    }
}
