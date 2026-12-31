package io.embercrypt.client;

import io.embercrypt.Navigation;
import net.minecraft.world.phys.Vec3;
import java.util.concurrent.atomic.AtomicLong;

/** Render thread publishes the focus associated with an actual vault camera position.
 * The sound thread never touches a client, world, or player object. */
public final class SoundFocus {
    private SoundFocus(){}
    private static final boolean BYPASS=Boolean.getBoolean("embercrypt.traceKeepCameraAudio");
    private static final long LIMIT=750_000_000L;
    private static final AtomicLong calls=new AtomicLong(), matches=new AtomicLong();
    private static volatile Sample newest, prior, older;
    private record Sample(double x,double y,double z,Vec3 focus,long nanos) {
        boolean matches(Vec3 v,long now){
            return now-nanos<LIMIT && Math.abs(x-v.f_82479_)<1.e-6
                && Math.abs(y-v.f_82480_)<1.e-6 && Math.abs(z-v.f_82481_)<1.e-6;
        }
    }
    public static void clear(){newest=null;prior=null;older=null;}
    public static void track(Navigation.Camera focus,double x,double y,double z){
        if(focus==null){clear();return;}
        Sample a=newest;
        if(a!=null && x==a.x && y==a.y && z==a.z && System.nanoTime()-a.nanos<LIMIT/3)return;
        older=prior;prior=a;
        newest=new Sample(x,y,z,new Vec3(focus.x(),focus.y(),focus.z()),System.nanoTime());
    }
    public static Vec3 locate(Vec3 original){
        Sample a=newest;
        if(a==null || original==null)return original;
        calls.incrementAndGet();
        long now=System.nanoTime();
        if(!a.matches(original,now))a=prior;
        if(a==null || !a.matches(original,now))a=older;
        if(a==null || !a.matches(original,now))return original;
        matches.incrementAndGet();
        return BYPASS?original:a.focus;
    }
    static String summary(){
        return " hearing="+(BYPASS?"original":"focus")+" matched/seen="+matches.get()+"/"+calls.get();
    }
}
