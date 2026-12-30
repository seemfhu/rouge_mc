package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.Navigation.Camera;
import java.util.Arrays;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.ModList;
import static java.lang.Math.*;

/** Optional first-sight animation of the vanilla 16 by 16 terrain meshes.
 * The visibility graph, block states, collision and chunk loading never change.
 * Each x/z footprint has one clock shared by all its vertical and material layers.
 */
public final class QuayRise {
    private QuayRise(){}
    private static final Window CITY=new Window();
    private static boolean enabled,armed;
    private static double eyeX,eyeY,eyeZ;

    static void toggle(){
        var mods=ModList.get();
        boolean external=mods.isLoaded("chunkanimator")||mods.isLoaded("embeddium")
            ||mods.isLoaded("rubidium")||mods.isLoaded("oculus")||mods.isLoaded("sodium");
        enabled=!enabled&&!external;
        reset();
        String note=external?"已有区块渲染模组 · 水城升起已停用":
            enabled?"区块升起 · 仅探索远景（实验）":"区块升起 · 关闭";
        Minecraft.m_91087_().f_91074_.m_5661_(Component.m_237113_(note),true);
    }
    public static void reset(){armed=false;CITY.valid=false;}
    // Once per orthographic camera update. Never start a clock underneath
    // a transition, during a fight, near the player, or upon turning it on.
    public static void frame(Camera view,double x,double y,double z){
        armed=false;
        if(!enabled)return;
        var f=VaultNet.frame();
        if(f==null||!Moon.series(f.seed())||f.room()<0||f.room()>=Arena.COUNT||
                VaultView.ground()!=Arena.height(f.room())+1||FloorTide.pauseEffects()){
            CITY.valid=false;
            return;
        }
        eyeX=x;eyeY=y;eyeZ=z;
        armed=CITY.prepare(f,view,System.nanoTime());
    }
    /** Ignore the reset uniform and any non-grid translation from another renderer. */
    public static float offset(float x,float y,float z){
        if(!armed||(x==0&&y==0&&z==0))return y;
        return y+CITY.sample(x+eyeX,y+eyeY,z+eyeZ);
    }

    static final class Window {
        private static final long DURATION=420_000_000L, SEEN=Long.MIN_VALUE;
        private static final double K=sqrt(.5),S=sin(toRadians(Navigation.PITCH)),C=cos(toRadians(Navigation.PITCH));
        // Up to eight sections across the 111 by 107 lake, including partial edges.
        private final long[] start=new long[64];
        private final float[] dy=new float[64];
        private boolean valid;
        private int seed,origin,tier,z0,deck;
        boolean prepare(VaultNet.Frame f,Camera v,long now){
            int layer=f.room()/3;
            boolean fresh=!valid||seed!=f.seed()||origin!=f.origin()||tier!=layer;
            if(fresh){
                Arrays.fill(start,0);
                valid=true;seed=f.seed();origin=f.origin();tier=layer;
                deck=Arena.height(f.room());
                z0=Math.floorDiv(origin+f.atlas().node(Moon.BOSS).z()-53,16)*16;
            }
            boolean animate=!fresh&&f.phase()==Journey.Phase.OPEN.ordinal()&&f.offer()==0;
            boolean moving=false;
            for(int i=0;i<64;i++){
                dy[i]=0;
                if(start[i]==SEEN)continue;
                double x=(i%8)*16-56-v.x(),z=(i/8)*16+z0+8-v.z();
                if(start[i]==0){
                    // Project the whole horizontal footprint and the height range
                    // of the shoreline. Extended screen axes alone overestimate
                    // at corners, so test the two world axes as well.
                    double hw=v.halfHeight()*v.aspect(),hh=v.halfHeight();
                    double low=(deck-3-v.y())*C,high=(deck+11-v.y())*C;
                    double t=K*S*(x+z);
                    if(abs(K*(x-z))>hw+16*K||t<low-hh-16*K*S||t>high+hh+16*K*S)continue;
                    double a=K*((low-hh)/S-hw)-8,b=K*((high+hh)/S+hw)+8;
                    if(x<a||z<a||x>b||z>b)continue;
                    start[i]=now;
                }
                double distance=hypot(max(0,abs(x)-8),max(0,abs(z)-8));
                long age=now-start[i];
                if(!animate||age<0||age>=DURATION||distance<7){
                    start[i]=SEEN;
                    continue;
                }
                dy[i]=(float)(-3.5*(1-sin(age*(PI*.5/DURATION)))*min(1,(distance-7)/3));
                moving=true;
            }
            return moving;
        }
        float sample(double x,double y,double z){
            int ix=(int)round(x),iy=(int)round(y),iz=(int)round(z);
            if(((ix|iy|iz)&15)!=0||abs(x-ix)>.002||abs(y-iy)>.002||abs(z-iz)>.002||
               iy+15<deck-4||iy>deck+16||ix< -64||ix>=64||iz<z0||iz>=z0+128)return 0;
            return dy[((iz-z0)>>4)*8+((ix+64)>>4)];
        }
    }
}
