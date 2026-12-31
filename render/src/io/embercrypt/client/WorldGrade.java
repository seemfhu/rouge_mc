package io.embercrypt.client;

import java.io.IOException;
import java.nio.ByteBuffer;
import static org.lwjgl.opengl.GL33C.*;

/**
 * World only, just before DepthCue binds its shader. The caller has validated
 * the main read/draw target, viewport, render phase, scissor, stencil, MSAA,
 * pixel unpack buffer and active output count. Its PortalSurface.State scopes
 * program, VAO, blend/cull/depth and texture units 0..2. Neither Irradiance
 * (unit 1) nor the original depth buffer is written. Render thread only.
 */
final class WorldGrade {
    private WorldGrade() {}
    private static final boolean SKIP=Boolean.getBoolean("embercrypt.skipGrade");
    private static final int FB=0x8D40, DRAW=0x8CA9, READ=0x8CA8, COMPLETE=0x8CD5;
    private static final int COLOR=0x8CE0, DEPTH=0x8D00, TYPE=0x8CD0, OBJECT=0x8CD1;
    private static final int UNIT=0x84C0, TEX=0x0DE1, BINDING=0x8069, NEAREST=0x2600;
    private static final int RGBA8=0x8058;
    private static final ByteBuffer MASK=ByteBuffer.allocateDirect(4);
    private static int shader, array, output, target, w, h;
    private static int checkedMain, checkedScene, checkedDepth;
    private static int cameraLoc, baseLoc, tierLoc, qualityLoc, styleLoc, windLoc;
    static float wind;
    private static boolean failed, samplers;

    private static boolean activeReported, skippedReported;
    static boolean blocked(){return SKIP || failed;}
    // A driver or pack can fail during reload. Retry on explicit input
    // only, never compile a broken program on every frame.
    static boolean retry(){
        if(SKIP || !failed)return false;
        skippedReported=failed=false;
        return true;
    }
    private static void skip(String reason){
        if(skippedReported)return;
        skippedReported=true;
        System.getLogger("embercrypt.grade").log(System.Logger.Level.WARNING,
                "[embercrypt.grade] Frame skipped: "+reason);
    }

    private static int attachment(int point) {
        if(glGetFramebufferAttachmentParameteri(DRAW,point,TYPE)!=0x1702) return 0; // GL_TEXTURE
        return glGetFramebufferAttachmentParameteri(DRAW,point,OBJECT);
    }

    private static boolean plain(int point,int id,int width,int height) {
        if(glGetFramebufferAttachmentParameteri(DRAW,point,0x8CD2)!=0 || // mip level
           glGetFramebufferAttachmentParameteri(DRAW,point,0x8CD3)!=0 || // cube face
           glGetFramebufferAttachmentParameteri(DRAW,point,0x8DA7)!=0 || // layered
           glGetFramebufferAttachmentParameteri(DRAW,point,0x8CD4)!=0) return false;
        if(glGetInteger(BINDING)!=id) return false;
        if(glGetTexLevelParameteri(TEX,0,0x1000)!=width ||
           glGetTexLevelParameteri(TEX,0,0x1001)!=height ||
           glGetTexParameteri(TEX,0x813C)!=0) return false;
        int format=glGetTexLevelParameteri(TEX,0,0x1003);
        if(point==COLOR) return format==RGBA8 || format==0x1908;
        return glGetTexParameteri(TEX,0x884C)==0 && // no shadow comparison
               (format==0x1902 || format==0x81A5 || format==0x81A6 || format==0x81A7 ||
                format==0x8CAC || format==0x88F0 || format==0x8CAD);
    }

    private static int uniform(String name) throws IOException {
        int u=glGetUniformLocation(shader,name);
        if(u<0) throw new IOException("Missing world uniform "+name);
        return u;
    }

    private static void prepare() throws IOException {
        int major=glGetInteger(0x821B);
        samplers=major>3 || major==3 && glGetInteger(0x821C)>=3;
        shader=PortalSurface.link(PortalSurface.resource("world.vert"),PortalSurface.resource("world.frag"));
        array=glGenVertexArrays();
        output=glGenTextures();
        target=glGenFramebuffers();
        if(shader==0 || array==0 || output==0 || target==0)
            throw new IOException("Cannot create world pass");
        glUseProgram(shader);
        glUniform1i(uniform("Scene"),0);
        glUniform1i(uniform("Irradiance"),1);
        glUniform1i(uniform("Depth"),2);
        cameraLoc=uniform("Camera");
        baseLoc=uniform("Base");
        tierLoc=uniform("Tier");
        qualityLoc=uniform("Quality");
        styleLoc=uniform("Style");
        windLoc=uniform("WindTime");
    }

    private static void check() throws IOException {
        int err=glGetError();
        if(err!=0) throw new IOException("World pass GL error 0x"+Integer.toHexString(err));
    }

    private static void apply(float[] camera,float bx,float by,float bz,
                              int width,int height,int tier,int quality) throws IOException {
        int main=glGetInteger(0x8CA6);
        if(main<=0 || glGetInteger(0x8CAA)!=main || glGetInteger(0x8825)!=COLOR){skip("custom draw target");return;}
        int scene=attachment(COLOR), depth=attachment(DEPTH);
        if(scene<=0 || depth<=0 || scene==depth || scene==output || depth==output){skip("missing scene or depth texture");return;}
        glGetBooleanv(0x0C23,MASK);
        if(MASK.get(0)==0 || MASK.get(1)==0 || MASK.get(2)==0 || MASK.get(3)==0){skip("masked channels");return;}
        if(glGetError()!=0){skip("pre-existing OpenGL error");return;}
        if(shader==0) prepare();

        // DepthCue restores its own samplers. We borrow unit 0 from its shade map,
        // and independently guard unit 2 since it may carry another mod's sampler.
        glActiveTexture(UNIT);
        int shade=glGetInteger(BINDING);
        glActiveTexture(UNIT+2);
        int saved=glGetInteger(BINDING), sampler=samplers?glGetInteger(0x8919):0;
        try {
            if(sampler!=0) glBindSampler(2,0);
            // Only repeat expensive format, dimension and layer queries when
            // the framebuffer, its texture IDs or the render size changes.
            boolean validate=main!=checkedMain || scene!=checkedScene || depth!=checkedDepth
                             || width!=w || height!=h;
            glBindTexture(TEX,depth);
            if(validate && !plain(DEPTH,depth,width,height)) {
                glGetError(); // A non-2D attachment may have rejected the bind.
                skip("unsupported depth attachment");
                return;
            }
            glActiveTexture(UNIT);
            glBindTexture(TEX,scene);
            if(validate) {
                if(!plain(COLOR,scene,width,height)) {
                    skip("unsupported color attachment");
                    glGetError();
                    return;
                }
                checkedMain=main;
                checkedScene=scene;
                checkedDepth=depth;
            }
            glBindFramebuffer(FB,target);
            if(w!=width || h!=height) {
                glBindTexture(TEX,output);
                glTexParameteri(TEX,0x2800,NEAREST);
                glTexParameteri(TEX,0x2801,NEAREST);
                glTexImage2D(TEX,0,RGBA8,width,height,0,0x1908,0x1401,0L);
                glFramebufferTexture2D(FB,COLOR,TEX,output,0);
                glBindTexture(TEX,scene);
                check();
                if(glCheckFramebufferStatus(FB)!=COMPLETE)
                    throw new IOException("Incomplete world framebuffer");
                w=width;
                h=height;
            }
            glUseProgram(shader);
            glBindVertexArray(array);
            glDisable(0x0B44); // cull
            glDisable(0x0B71); // depth
            glDisable(0x0BE2); // blend
            glDepthMask(false);
            glUniformMatrix4fv(cameraLoc,false,camera);
            glUniform3f(baseLoc,bx,by,bz);
            glUniform1i(tierLoc,tier);
            glUniform1i(qualityLoc,quality);
            Look.apply(styleLoc,tier);
            glUniform1f(windLoc,wind);
            glDrawArrays(4,0,3);
            check(); // Never replace the scene with an invalid temporary image.
            glBindFramebuffer(DRAW,main);
            // Copy only the right half in comparison mode. The world,
            // water, actors, lights and HUD are all still drawn just once.
            int x=Look.split?w/2:0;
            glBlitFramebuffer(x,0,w,h,x,0,w,h,0x4000,NEAREST);
            check();
            if(!activeReported){
                activeReported=true;
                System.getLogger("embercrypt.grade").log(System.Logger.Level.INFO,
                        "[embercrypt.grade] Active "+w+"x"+h+" quality="+quality);
            }
        } finally {
            glBindFramebuffer(FB,main);
            glActiveTexture(UNIT);
            glBindTexture(TEX,shade);
            glActiveTexture(UNIT+2);
            glBindTexture(TEX,saved);
            if(sampler!=0) glBindSampler(2,sampler);
            glActiveTexture(UNIT+1);
        }
    }

    static void draw(float[] camera,float bx,float by,float bz,
                     int width,int height,int tier,int quality) {
        if(SKIP || failed || width<32 || height<32) return;
        if(quality<=0) {
            if(target!=0) close();
            return;
        }
        try {
            apply(camera,bx,by,bz,width,height,tier,quality);
        } catch(IOException | RuntimeException | LinkageError e) {
            failed=true;
            System.getLogger("embercrypt.grade").log(System.Logger.Level.WARNING,
                    "World grading skipped. Terrain lighting remains active.",e);
            close();
        }
    }

    static void close() {
        try {
            if(target!=0) glDeleteFramebuffers(target);
            if(output!=0) glDeleteTextures(output);
            if(array!=0) glDeleteVertexArrays(array);
            if(shader!=0) glDeleteProgram(shader);
        } finally {
            shader=array=output=target=w=h=0;
            checkedMain=checkedScene=checkedDepth=0;
            activeReported=false;
        }
    }
}
