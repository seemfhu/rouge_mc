package io.embercrypt.client;

/** Session-local comparison switch. Only called by VaultView's guarded
 * key-press path. No input or config is changed in other dimensions. */
final class Look {
    private static boolean enabled=true;
    static boolean split;

    // At build time Patch wires this to the same action bar as DepthCue.
    private static void tip(String text){}

    static int key(int key,int mods){
        if(key==296 && (mods & 14)==0){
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
    static void draw(float[] camera,float x,float y,float z,int w,int h,int tier,int quality){
        WorldGrade.draw(camera,x,y,z,w,h,tier,enabled?quality:0);
    }
}
