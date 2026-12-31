package org.lwjgl.opengl;

import java.nio.ByteBuffer;

/** Compile signatures only. Never package this file or its class. */
public final class GL33C {
    public static native int glGetInteger(int name);
    public static native int glGetError();
    public static native void glGetBooleanv(int name, ByteBuffer values);
    public static native int glGetFramebufferAttachmentParameteri(int target,int point,int param);
    public static native void glBindFramebuffer(int target,int fbo);
    public static native int glGenFramebuffers();
    public static native void glDeleteFramebuffers(int id);
    public static native void glFramebufferTexture2D(int target,int point,int type,int texture,int level);
    public static native int glCheckFramebufferStatus(int target);
    public static native void glBlitFramebuffer(int x0,int y0,int x1,int y1,int u0,int v0,int u1,int v1,int mask,int filter);
    public static native void glActiveTexture(int unit);
    public static native int glGenTextures();
    public static native void glBindTexture(int type,int texture);
    public static native void glBindSampler(int unit,int sampler);
    public static native int glGetTexLevelParameteri(int type,int level,int name);
    public static native int glGetTexParameteri(int type,int name);
    public static native void glTexParameteri(int type,int name,int value);
    public static native void glTexImage2D(int target,int level,int internal,int width,int height,int border,int format,int type,long address);
    public static native void glDeleteTextures(int texture);
    public static native int glGenVertexArrays();
    public static native void glBindVertexArray(int array);
    public static native void glDeleteVertexArrays(int array);
    public static native void glUseProgram(int program);
    public static native void glDeleteProgram(int program);
    public static native int glGetUniformLocation(int program,CharSequence name);
    public static native void glUniform1i(int id,int value);
    public static native void glUniform4f(int id,float x,float y,float z,float w);
    public static native void glUniform3f(int id,float x,float y,float z);
    public static native void glUniformMatrix4fv(int id,boolean transpose,float[] data);
    public static native void glUniform1f(int id,float x);
    public static native void glUniform2f(int id,float x,float y);
    public static native void glUniform4fv(int id,float[] data);
    public static native void glEnable(int flag);
    public static native void glBlendFuncSeparate(int srcRGB,int dstRGB,int srcAlpha,int dstAlpha);
    public static native void glBlendEquationSeparate(int rgb,int alpha);
    public static native void glDepthFunc(int func);
    public static native void glCopyTexSubImage2D(int target,int level,int xoffset,int yoffset,int x,int y,int w,int h);
    public static native void glDisable(int flag);
    public static native void glDepthMask(boolean value);
    public static native void glDrawArrays(int mode,int first,int count);
}
