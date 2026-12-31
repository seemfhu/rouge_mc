package io.embercrypt.client;

/** Session-local comparison switch. Only called by VaultView's guarded
 * key-press path. No input or config is changed in other dimensions. */
final class Look {
    private static boolean enabled=true;
    static boolean split;
    private static int override;
    private static final String[] NAMES={"自动 · 随楼层","A · 月夜写实","B · 微缩童话","C · 暗黑奇幻","D · 暮色融合"};

    static int fog(int tier){
        return Dusk.resolve(tier,override).fog;
    }

    static void apply(int location,int tier){
        Dusk p=Dusk.resolve(tier,override);
        org.lwjgl.opengl.GL33C.glUniform4f(location,p.a,p.b,p.c,p.d);
    }

    // At build time Patch wires this to the same action bar as DepthCue.
    private static void tip(String text){}

    static int key(int key,int mods){
        // GLFW: Ctrl + F7 cycles; Ctrl + Shift + F7 jumps straight to Auto.
        if(key==296 && (mods & 14)==2){
            override=(mods&1)==0?(override+1)%NAMES.length:0;
            String state="沉月光影  ·  "+NAMES[override];
            System.getLogger("embercrypt.grade").log(System.Logger.Level.INFO,"Ctrl+F7 "+state);
            tip(state);
        }else if(key==296 && (mods & 14)==0){
            if(WorldGrade.retry()){
                enabled=true;
                split=false;
                tip("正在重试建筑光照 · 可在日志中检查启用状态");
                return key;
            }
            if(WorldGrade.blocked()){
                tip("建筑光照不可用 · 请检查 embercrypt.grade 日志或启动参数");
                return key;
            }
            if(DepthCue.setting()==DepthCue.Mode.OFF || !DepthCue.quality().lit()){
                tip("建筑光照需要开启地形光影 · Shift+F8 开启，Ctrl+F8 选均衡或精致");
                return key;
            }
            if((mods&1)!=0){
                split=!split;
                enabled=true;
            }else{
                enabled=split || !enabled;
                split=false;
            }
            String state=split?"同屏对比  ·  左侧关闭   |   右侧开启":"建筑光照  ·  "+(enabled?"开启":"关闭");
            System.getLogger("embercrypt.grade").log(System.Logger.Level.INFO,"F7 "+state);
            tip(state);
        }
        return key;
    }
    static void draw(float[] camera,float x,float y,float z,int w,int h,int tier,int quality,float time){
        WorldGrade.wind=VaultAir.decorations()?time:-1;
        WorldGrade.draw(camera,x,y,z,w,h,tier,enabled?quality:0);
    }
}
