"""Render and packet API fixtures. No GPU, Forge or game classes are bundled."""
extend('PlayerEvent','public static class PlayerLoggedOutEvent extends PlayerEvent{}')
extend('RenderGuiEvent','public static class Pre extends RenderGuiEvent{}')
forge('client.event.RenderHandEvent','','class',' extends Event')
forge('client.event.ClientPlayerNetworkEvent','public static class LoggingOut extends ClientPlayerNetworkEvent{}','class',' extends Event')
extend('ScreenEvent','public Screen getScreen(){return null;}public static class Render extends ScreenEvent{public static class Pre extends Render{}}')
forge('client.event.RenderLevelStageEvent','''public static class Stage{public static final Stage AFTER_LEVEL=new Stage(),AFTER_CUTOUT_BLOCKS=new Stage();}
public Stage getStage(){return Stage.AFTER_LEVEL;} public Camera getCamera(){return new Camera();} public Matrix4f getProjectionMatrix(){return new Matrix4f();}''','class',' extends Event')
mc('client.gui.screens.ProgressScreen','','class',' extends Screen')
mc('client.gui.screens.ReceivingLevelScreen','','class',' extends Screen')
mc('client.renderer.LevelRenderer','public boolean m_202430_(BlockPos pos){return true;}')
extend('ClientLevel','public boolean m_46805_(BlockPos pos){return true;}')
extend('Camera','public Vec3 m_90583_(){return new Vec3(0,0,0);}')
extend('Minecraft','public LevelRenderer f_91060_=new LevelRenderer();public boolean m_91104_(){return false;}public RenderTarget target=new RenderTarget();public RenderTarget m_91385_(){return target;}')
api('com.mojang.blaze3d.pipeline.RenderTarget','public int f_83915_=1600,f_83916_=900,f_83920_=0;public boolean f_83919_=true;public int m_83980_(){return 1;}')
api('org.joml.Matrix3fc','','interface')
api('org.joml.Matrix3f','','class',' implements Matrix3fc')
api('org.joml.Matrix4fc','','interface')
extend('Matrix4f','''public Matrix4f(){} public Matrix4f(Matrix4fc m){}public Matrix4f(Matrix3fc m){}
public Matrix4f invert(){return this;} public Matrix4f mul(Matrix4fc m){return this;} public float[] get(float[] v){return v;}''',' implements Matrix4fc')
api('com.mojang.blaze3d.systems.RenderSystem','public static Matrix3f getInverseViewRotationMatrix(){return new Matrix3f();}')
# Instrumented state for the GL transaction tests.
api('org.lwjgl.opengl.GL33C','''
public static final java.util.Map<Integer,Integer> state=new java.util.HashMap<>();
public static final java.util.Set<Integer> enabled=new java.util.HashSet<>();
public static final java.util.Set<Integer> live=new java.util.HashSet<>();
public static int serial=140,draws,depthCopies,colourCopies,error,failAt;
private static int gen(){live.add(++serial);return serial;}
public static int glGetInteger(int k){return state.getOrDefault(k==32873?glGetInteger(34016):k,0);}
public static boolean glGetBoolean(int k){return glGetInteger(k)!=0;}
public static void glActiveTexture(int k){state.put(34016,k);}
public static void glBindTexture(int target,int id){state.put(glGetInteger(34016),id);}
public static void glUseProgram(int id){state.put(35725,id);}
public static void glBindVertexArray(int id){state.put(34229,id);}
public static void glDepthMask(boolean b){state.put(2930,b?1:0);}
public static boolean glIsEnabled(int k){return enabled.contains(k);}
public static void glEnable(int k){enabled.add(k);}public static void glDisable(int k){enabled.remove(k);}
public static void glBlendFuncSeparate(int a,int b,int c,int d){state.put(32969,a);state.put(32968,b);state.put(32971,c);state.put(32970,d);}
public static void glBlendEquationSeparate(int a,int b){state.put(32777,a);state.put(34877,b);}
public static int glGenTextures(){return gen();} public static void glDeleteTextures(int id){live.remove(id);}
public static int glGenVertexArrays(){return gen();} public static void glDeleteVertexArrays(int id){live.remove(id);}
public static int glGetError(){int n=error;error=0;return n;}
public static void glTexParameteri(int a,int b,int c){}
public static void glCopyTexImage2D(int a,int b,int c,int d,int e,int f,int g,int h){if(c==32856){colourCopies++;if(failAt==1)error=1282;}else{depthCopies++;if(failAt==2)error=1282;}}
public static void glCopyTexSubImage2D(int a,int b,int c,int d,int e,int f,int g,int h){depthCopies++;if(failAt==2)error=1282;}
public static int glCreateProgram(){return gen();}public static void glDeleteProgram(int id){live.remove(id);}
public static int glCreateShader(int k){return gen();}public static void glDeleteShader(int id){live.remove(id);}
public static void glCompileShader(int k){} public static void glShaderSource(int k,CharSequence s){}
public static void glAttachShader(int p,int s){} public static void glLinkProgram(int k){}
public static int glGetShaderi(int s,int k){return failAt==3?0:1;} public static String glGetShaderInfoLog(int s){return "mock shader error";}
public static int glGetProgrami(int p,int k){return failAt==4?0:1;}public static String glGetProgramInfoLog(int p){return "mock link error";}
public static int glGetUniformLocation(int p,CharSequence k){return 0;}public static void glUniform1f(int l,float x){} public static void glUniform1i(int l,int x){}
public static void glUniform3f(int l,float x,float y,float z){} public static void glUniformMatrix4fv(int l,boolean t,float[] data){}
public static void glDrawArrays(int kind,int first,int n){
if(attachments.containsKey(glGetInteger(36006))&&attachments.get(glGetInteger(36006))==glGetInteger(32873))
 throw new AssertionError("texture feedback loop");
draws++;if(failAt==5||failAt==8&&draws==4)throw new IllegalStateException("mock GL failure");}
''')
extend('Input','public boolean f_108568_,f_108569_,f_108570_,f_108571_,f_108572_;')
# The bloom pass samples the live colour attachment into a separate pyramid.
api('org.lwjgl.opengl.GLCapabilities','public boolean OpenGL33=true;')
api('org.lwjgl.opengl.GL','public static final GLCapabilities caps=new GLCapabilities();public static GLCapabilities getCapabilities(){return caps;}')
extend('GL33C','''
public static int[] viewport={0,0,1600,900};
public static int attachment=71,attachmentType=5890,allocations,checks,samplerChanges;
public static final java.util.Map<Integer,Integer> attachments=new java.util.HashMap<>();
public static int glGetFramebufferAttachmentParameteri(int t,int slot,int key){return key==36048?attachmentType:attachment;}
public static int glGenFramebuffers(){return failAt==7?0:gen();}
public static void glDeleteFramebuffers(int id){live.remove(id);attachments.remove(id);}
public static void glBindFramebuffer(int kind,int id){state.put(36006,id);state.put(36010,id);}
public static void glFramebufferTexture2D(int target,int slot,int t,int id,int level){attachments.put(glGetInteger(36006),id);}
public static void glGetIntegerv(int key,int[] dst){System.arraycopy(viewport,0,dst,0,4);}
public static void glViewport(int x,int y,int w,int h){viewport=new int[]{x,y,w,h};}
public static void glBindSampler(int i,int id){samplerChanges++;state.put(35097,id);}
public static int glCheckFramebufferStatus(int k){return failAt==6&&++checks==2?36054:36053;}
public static void glTexImage2D(int t,int l,int f,int w,int h,int b,int c,int p,long ptr){
 if(w<1||h<1||ptr!=0||f!=35898)throw new AssertionError("unexpected light target");
 allocations++;
}
''')

# Only the local audio instances owned by the optional victory film.
extend('SoundEvent','''public ResourceLocation location;
public static SoundEvent m_262824_(ResourceLocation id){var sound=new SoundEvent();sound.location=id;return sound;}''')
mc('client.resources.sounds.SoundInstance','','interface')
mc('client.resources.sounds.SimpleSoundInstance','''public String id;public float pitch,volume;
public static SimpleSoundInstance m_119755_(SoundEvent s,float p,float v){
    var result=new SimpleSoundInstance();result.id=s.location.toString();result.pitch=p;result.volume=v;return result;
}''','class',' implements SoundInstance')
mc('client.sounds.SoundManager','''public java.util.List<SoundInstance> started=new java.util.ArrayList<>(),stopped=new java.util.ArrayList<>();
public boolean fail;
public void m_120399_(SoundInstance s){stopped.add(s);}
public void m_120367_(SoundInstance s){if(fail)throw new IllegalStateException("no sound device");started.add(s);}''')
extend('Minecraft','private final SoundManager audio=new SoundManager(); public SoundManager m_91106_(){return audio;}')

