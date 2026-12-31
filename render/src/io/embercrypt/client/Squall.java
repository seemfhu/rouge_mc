package io.embercrypt.client;

import io.embercrypt.Navigation;
import java.io.IOException;
import static org.lwjgl.opengl.GL33C.*;

/** Fifth-floor weather only. Called on StormFront's render thread with
 * depth read-only, premultiplied blending, state restoration and clock. */
final class Squall {
    private static final boolean NO_FLASH=Tides.disabled("storm.flash","noFlash");
    private static final boolean NO_THUNDER=Tides.disabled("storm.thunder","noThunder");
    private static final boolean NO_LENS=Tides.disabled("storm.lensDrops","noLensRain");
    private static final boolean NO_DRUM=Tides.disabled("storm.rainSound","noRainSound");
    private static final int[] X={11,26,9,-25,26,-9,22,18}, Z={39,8,26,-5,-6,26,19,-24};
    private static int previous=-1;
    private static float now,previousAge,thunderAt,nextRain;
    private static boolean sounded,badAudio;
    private static final int TEX=0x0de1, DRAW=0x8ca9, COLOR=0x8ce0;
    private static int lens,glass,amount,texture,target,w,h;
    private static boolean badGlass,badCopy,samplers;
    private static final System.Logger LOG=System.getLogger("embercrypt.storm");
    private Squall(){}
    // Build-time mappings in StormPatch.java, no client stubs in the mod.
    static Object screen(){ return null; }
    static void sound(String path,double x,double y,double z,float volume,float pitch){}

    static float age(float time){
        return (float)(time%16f-3.25-1.28*Math.sin(Math.floor(time/16.)*(Math.PI*.75)));
    }
    private static float ease(float u){
        float t=Math.max(0,Math.min(1,u));
        return t*t*(3-2*t);
    }
    static float flash(float time){
        if(NO_FLASH)return 0;
        float a=age(time);
        // A dim cloud leader, then a single sustained flash and a long tail.
        return .19f*ease((a+.46f)/.32f)*(1-ease((a+.05f)/.46f))
                +.81f*ease((a+.10f)/.14f)*(1-ease((a-.12f)/1.12f));
    }
    static void silence(){
        previous=-1;
        nextRain=0;
        sounded=true;
    }
    static void phase(float time,Navigation.Camera camera,int center){
        now=time;
        if(badAudio || (NO_DRUM && NO_THUNDER))return;
        if(screen()!=null){silence();return;}
        float a=age(time);
        int slot=((int)(time/16))&7;
        double dx=X[slot]-camera.x(),dz=Z[slot]+center-camera.z();
        if(slot!=previous || a<previousAge-.05f || a>previousAge+.65f){
            // Never queue sounds across pauses, transitions, menus or logouts.
            previous=slot;
            sounded=a>=0;
            thunderAt=Float.POSITIVE_INFINITY;
            nextRain=time+.10f;
        }
        previousAge=a;
        try {
            if(!NO_THUNDER && !sounded && a>=0){
                double distance=Math.hypot(dx,dz);
                if(!Float.isFinite(thunderAt))thunderAt=.19f+(float)Math.min(1.31,distance*.026);
                if(a>=thunderAt){
                    sounded=true;
                    double f=Math.min(.75,6./Math.max(1.,distance));
                    sound("entity.lightning_bolt.thunder",camera.x()+dx*f,camera.y(),camera.z()+dz*f,
                          (float)(.87/(1.+distance*.011)),.80f+.034f*(slot%5));
                }
            }
            if(!NO_DRUM && time>=nextRain){
                float gust=StormFront.gust(time);
                double side=(Math.floor(time*3)%2==0?-2.75:2.75);
                boolean sheltered=Math.abs(camera.x())<9. && camera.z()-center>32.;
                sound(sheltered?"weather.rain.above":"weather.rain",camera.x()+side,camera.y()+1,camera.z()-side,
                      sheltered?.17f:.23f+.14f*gust,.86f+.19f*gust);
                nextRain=time+.88f-.28f*gust;
            }
        }catch(RuntimeException|LinkageError e){
            badAudio=true;
            LOG.log(System.Logger.Level.WARNING,"Local rain and thunder unavailable",e);
        }
    }
    static void paint(boolean late,int layer,int vertices,int[] viewport){
        if(!late)return;
        var quality=DepthCue.quality();
        // The first batch of rain has already run. Reuse it for impacts and
        // a sparse foreground layer. Discarded cells collapse offscreen.
        if(quality!=DepthCue.Quality.LOW){
            glUniform1i(layer,2);
            glDrawArrays(4,0,vertices);
        }
        float a=age(now);
        if(!NO_FLASH && a>-.16f && a<.78f){
            glUniform1i(layer,3);
            glDrawArrays(4,0,6*(48+4*12+1));
        }
        if(NO_LENS || badGlass || quality==DepthCue.Quality.LOW || screen()!=null)return;
        try {
            // PortalSurface.State restores texture bindings, depth, VAO and program.
            if(lens==0){
                lens=PortalSurface.link(PortalSurface.resource("squall.vert"),PortalSurface.resource("squall.frag"));
                glass=glGetUniformLocation(lens,"Glass");
                amount=glGetUniformLocation(lens,"Refract");
                int major=glGetInteger(0x821b);
                samplers=major>3 || major==3 && glGetInteger(0x821c)>=3;
            }
            glUseProgram(lens);
            glActiveTexture(0x84c0);
            int sampler=samplers?glGetInteger(0x8919):0;
            try{
                if(sampler!=0)glBindSampler(0,0);
                // Only HIGH copies the world, and only at one sixteenth area.
                // No CPU readback or depth write. The HUD has not been drawn.
                boolean refraction=quality==DepthCue.Quality.HIGH && !badCopy
                    && capture(viewport[2],viewport[3]);
                if(!refraction)glBindTexture(TEX,0);
                glUniform1i(amount,refraction?1:0);
                glUniform4f(glass,now,StormFront.gust(now),flash(now),viewport[2]/(float)viewport[3]);
                glDisable(0x0b71);
                glDrawArrays(4,0,6*(refraction?104:68));
            } finally {
                if(sampler!=0)glBindSampler(0,sampler);
            }
        } catch(IOException|RuntimeException|LinkageError e){
            badGlass=true;
            LOG.log(System.Logger.Level.WARNING,"Lens rain disabled. Weather remains active.",e);
        }
    }
    private static boolean capture(int width,int height){
        int main=glGetInteger(0x8ca6);
        int sw=Math.max(1,width/4),sh=Math.max(1,height/4);
        if(glGetError()!=0)return false;
        if(texture==0)texture=glGenTextures();
        if(target==0)target=glGenFramebuffers();
        if(texture==0 || target==0){badCopy=true;return false;}
        glBindTexture(TEX,texture);
        glBindFramebuffer(DRAW,target);
        try {
            if(w!=sw || h!=sh){
                glTexParameteri(TEX,0x2800,0x2601);
                glTexParameteri(TEX,0x2801,0x2601);
                glTexParameteri(TEX,0x2802,0x812f);
                glTexParameteri(TEX,0x2803,0x812f);
                glTexImage2D(TEX,0,0x8058,sw,sh,0,0x1908,0x1401,0L);
                glFramebufferTexture2D(DRAW,COLOR,TEX,texture,0);
                if(glCheckFramebufferStatus(DRAW)!=0x8cd5 || glGetError()!=0){
                    glGetError();
                    badCopy=true;
                    return false;
                }
                w=sw;
                h=sh;
            }
            glBlitFramebuffer(0,0,width,height,0,0,w,h,0x4000,0x2601);
            badCopy=glGetError()!=0;
            return !badCopy;
        } finally {
            glBindFramebuffer(DRAW,main);
        }
    }
    static void close(){
        silence();
        if(texture!=0)glDeleteTextures(texture);
        if(target!=0)glDeleteFramebuffers(target);
        if(lens!=0)glDeleteProgram(lens);
        lens=target=texture=w=h=0;
        badGlass=badCopy=false;
    }
}
