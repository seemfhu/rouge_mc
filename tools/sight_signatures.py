"""Small Forge 47, Minecraft 1.20.1 and LWJGL signatures used by the ground overlay."""
extend('Entity','public Vec3 m_20318_(float t){return new Vec3(m_20185_(),m_20186_(),m_20189_());}')
extend('PoseStack','''public Pose m_85850_(){return new Pose();}
public static final class Pose{public Matrix4f m_252922_(){return new Matrix4f();}}''')
extend('RenderLevelStageEvent','''public float getPartialTick(){return .5f;}
public PoseStack getPoseStack(){return new PoseStack();}''')
extend('GL33C','''
public static int groundBatches;
public static float[] lastSightTiles;
public static void glDepthFunc(int test){state.put(2932,test);}
public static void glUniform4fv(int id,float[] v){
    if(v.length%4!=0||v.length>384||!glIsEnabled(2929)||glGetBoolean(2930)||glGetInteger(2932)!=515)
        throw new AssertionError("invalid ground batch");
    lastSightTiles=v.clone();groundBatches++;
}
''')
