package org.lwjgl.opengl;
 public final class GL33C {
 public static int read=7,draw=7,depth=33,submitted,glCalls;
 public static float matrix;
 
public static void glActiveTexture(int a0){glCalls++;}
public static void glBindFramebuffer(int a0,int a1){glCalls++;if(a0==36009)draw=a1;}
public static void glBindSampler(int a0,int a1){glCalls++;}
public static void glBindTexture(int a0,int a1){glCalls++;}
public static void glBindVertexArray(int a0){glCalls++;}
public static void glBlendEquationSeparate(int a0,int a1){glCalls++;}
public static void glBlendFuncSeparate(int a0,int a1,int a2,int a3){glCalls++;}
public static void glBlitFramebuffer(int a0,int a1,int a2,int a3,int a4,int a5,int a6,int a7,int a8,int a9){glCalls++;}
public static int glCheckFramebufferStatus(int a0){glCalls++;return 36053;}
public static void glDeleteFramebuffers(int a0){glCalls++;}
public static void glDeleteProgram(int a0){glCalls++;}
public static void glDeleteTextures(int a0){glCalls++;}
public static void glDeleteVertexArrays(int a0){glCalls++;}
public static void glDepthFunc(int a0){glCalls++;}
public static void glDepthMask(boolean a0){glCalls++;}
public static void glDisable(int a0){glCalls++;}
public static void glDrawArrays(int a0,int a1,int a2){glCalls++;if(read!=7||draw!=7)throw new AssertionError("wrong target");submitted++;}
public static void glEnable(int a0){glCalls++;}
public static void glFramebufferTexture2D(int a0,int a1,int a2,int a3,int a4){glCalls++;}
public static int glGenFramebuffers(){glCalls++;return 3;}
public static int glGenTextures(){glCalls++;return 3;}
public static int glGenVertexArrays(){glCalls++;return 3;}
public static int glGetError(){glCalls++;return 0;}
public static int glGetFramebufferAttachmentParameteri(int a0,int a1,int a2){glCalls++;return a2==36048?5890:depth;}
public static int glGetInteger(int a0){glCalls++;return switch(a0){case 36010->read;case 36006->draw;case 0x821B->3;case 0x821C->2;default->0;};}
public static void glGetIntegerv(int a0,int[] a1){glCalls++;a1[2]=2048;a1[3]=927;}
public static int glGetUniformLocation(int a0,CharSequence a1){glCalls++;return 3;}
public static boolean glIsEnabled(int a0){glCalls++;return false;}
public static void glTexImage2D(int a0,int a1,int a2,int a3,int a4,int a5,int a6,int a7,long a8){glCalls++;}
public static void glTexParameteri(int a0,int a1,int a2){glCalls++;}
public static void glUniform1i(int a0,int a1){glCalls++;}
public static void glUniform3f(int a0,float a1,float a2,float a3){glCalls++;}
public static void glUniform4f(int a0,float a1,float a2,float a3,float a4){glCalls++;}
public static void glUniformMatrix4fv(int a0,boolean a1,float[] a2){glCalls++;matrix=a2[0];}
public static void glUseProgram(int a0){glCalls++;}
}
