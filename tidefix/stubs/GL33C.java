package org.lwjgl.opengl;
public class GL33C {
    public static native int glGetInteger(int key);
    public static native boolean glIsEnabled(int key);
    public static native void glGetIntegerv(int key, int[] values);
    public static native int glGetFramebufferAttachmentParameteri(int target,int attachment,int pname);
    public static native void glDeleteProgram(int p);
}
