"""Client-only local player render hook and the depth-only silhouette target."""
def outline_edit(name,old,new):
    path,body,decl,base=classes[name]
    classes[name]=(path,body.replace(old,new),decl,base)

if "String target()" not in classes["At"][1]:
    extend("At",'String target() default "";')
extend("Entity","public boolean m_20145_(){return false;}")
extend("Matrix4f","public Matrix4f set(Matrix4fc m){return this;}")
if 'AFTER_ENTITIES' not in classes['RenderLevelStageEvent'][1]:
    outline_edit('RenderLevelStageEvent','class Stage{','class Stage{ public static final Stage AFTER_ENTITIES=new Stage();')
if 'AFTER_TRIPWIRE_BLOCKS' not in classes['RenderLevelStageEvent'][1]:
    outline_edit('RenderLevelStageEvent','class Stage{','class Stage{ public static final Stage AFTER_TRIPWIRE_BLOCKS=new Stage();')
mc('client.player.AbstractClientPlayer','','class',' extends Player')
extend('LocalPlayer','',' extends AbstractClientPlayer')
api('com.mojang.blaze3d.vertex.VertexConsumer','''
    VertexConsumer m_5483_(double x,double y,double z);
    VertexConsumer m_6122_(int r,int g,int b,int a);
    VertexConsumer m_7421_(float u,float v);
    VertexConsumer m_7122_(int u,int v);
    VertexConsumer m_7120_(int u,int v);
    VertexConsumer m_5601_(float x,float y,float z);
    void m_5752_();
    void m_7404_(int r,int g,int b,int a);
    void m_141991_();
''','interface')
mc('client.renderer.RenderType')
mc('client.renderer.MultiBufferSource','VertexConsumer m_6299_(RenderType type);','interface')
mc('client.model.EntityModel','public void m_7695_(PoseStack pose,VertexConsumer sink,int packed,int overlay,float a,float b,float c,float d){}','class','<T extends Entity>')
mc('client.model.PlayerModel','','class','<T extends LivingEntity> extends EntityModel<T>')
mc('client.renderer.entity.LivingEntityRenderer','''
    public M m_7200_(){return null;}
    public void m_7392_(T actor,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int packed){
        m_7200_().m_7695_(pose,buffers.m_6299_(null),packed,0,1,1,1,1);
    }
''','class','<T extends LivingEntity,M extends EntityModel<T>>')
mc('client.renderer.entity.player.PlayerRenderer','public ResourceLocation m_5478_(AbstractClientPlayer actor){return new ResourceLocation("test","skin");}','class',' extends LivingEntityRenderer<AbstractClientPlayer,PlayerModel<AbstractClientPlayer>>')
mc('client.renderer.texture.AbstractTexture','public int m_117963_(){return 22;}')
mc('client.renderer.texture.TextureManager','public AbstractTexture m_118506_(ResourceLocation key){return new AbstractTexture();}')
extend('Minecraft','public TextureManager m_91097_(){return new TextureManager();}')
extend('RenderSystem','public static Matrix4f getProjectionMatrix(){return new Matrix4f();} public static Matrix4f getModelViewMatrix(){return new Matrix4f();}')
outline_edit('Matrix4f','get(float[] v){return v;}','get(float[] v){v[0]=v[5]=v[10]=v[15]=1;return v;}')
outline_edit('GL33C','if(w<1||h<1||ptr!=0||f!=35898)', 'if(f==33190&&w==256&&h==256&&c==6402&&p==5125&&ptr==0){maskAllocations++;return;} if(w<1||h<1||ptr!=0||f!=35898)')
outline_edit('GL33C','draws++;if(failAt', '''if(glIsEnabled(3042)&&glGetInteger(32777)==32776){
    if(!attachments.containsKey(glGetInteger(36006))||glGetBoolean(2930)||glIsEnabled(2929))throw new AssertionError("invalid peak merge");
    peakMerges++;
}
draws++;if(failAt''')
extend('GL33C','''
    public static int peakMerges;
    public static int maskAllocations,contourVertices,contourUV,clears;
    public static void glDrawBuffer(int mode){}
    public static void glReadBuffer(int mode){}
    public static void glClearBufferfv(int k,int i,float[] v){
        if(k!=6145||v[0]!=1||!glGetBoolean(2930))throw new AssertionError("invalid mask clear");
        clears++;
    }
    public static void glUniform4f(int k,float x,float y,float z,float w){}
    public static void glUniform4fv(int k,java.nio.FloatBuffer data){
        if(!data.isDirect()||data.remaining()>384||data.remaining()%16!=0||glGetInteger(2932)!=513||!glGetBoolean(2930))
            throw new AssertionError("invalid mask submission");
        contourVertices+=data.remaining()/4;
    }
    public static void glUniform2fv(int k,java.nio.FloatBuffer data){contourUV+=data.remaining()/2;}
''')

