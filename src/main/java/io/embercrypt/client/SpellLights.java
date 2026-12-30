package io.embercrypt.client;

import io.embercrypt.*;
import io.embercrypt.VaultNet.LightRay;
import io.embercrypt.VaultNet.Lights;
import net.minecraft.client.Minecraft;
import static java.lang.Math.*;

/** Tick-time projection of short spell paths onto the same local coordinates
 * as the lighting mesh. No entity lookup, ray casts or per-frame allocations. */
final class SpellLights {
    private SpellLights(){}
    private static final int MAX=8;
    private static final LightRay[] live=new LightRay[MAX];
    private static final long[] start=new long[MAX];
    private static Lights scope;
    private static int next,offsetZ,offsetY;
    private static void reset(){
        if(scope!=null)java.util.Arrays.fill(live,null);
        scope=null;next=0;
    }
    static void clear(){
        reset();
        VaultNet.clearLights();
    }
    static int sample(VaultNet.Frame f,float partial,int centerZ,int deckY,int limit,float[] points,float[] colors){
        var mc=Minecraft.m_91087_();
        if(limit<=0||f==null||!Moon.series(f.seed())||f.phase()!=Journey.Phase.COMBAT.ordinal()||
                f.offer()!=0||FloorTide.active()||mc.f_91073_==null||mc.f_91074_==null||!mc.f_91074_.m_6084_()){
            clear();
            return 0;
        }
        if(scope!=null&&!scope.matches(f))reset();
        long now=mc.f_91073_.m_46467_();
        for(Lights batch;(batch=VaultNet.pollLights())!=null;){
            if(!batch.matches(f))continue;
            scope=batch;
            offsetZ=f.origin()+f.atlas().node(Moon.BOSS).z()-centerZ;
            offsetY=Arena.height(f.room())-deckY;
            for(int i=0;i<batch.rays().size();i++){
                live[next]=batch.rays().get(i);
                start[next]=now;
                next=(next+1)%MAX;
            }
        }
        if(scope==null)return 0;
        // Newest first for the reduced budget. Expired slots never queue up.
        int n=0;
        for(int i=0;i<MAX;i++){
            int slot=(next+MAX-1-i)%MAX;
            var ray=live[slot];
            if(ray==null)continue;
            float age=(now-start[slot])+partial;
            int flight=ray.ticks();
            if(age<0||age>=(flight==0?9:flight+1.5f)){
                live[slot]=null;
                continue;
            }
            if(n>=limit)continue;
            float t=flight==0?0:min(1,age/flight);
            float gain=flight==0?1-age/9f:1-max(0,age-flight)/1.5f;
            gain*=gain*(3-2*gain);
            int a=ray.from(),b=ray.to(),k=4*n++;
            points[k]  =LightRay.x(a)+(LightRay.x(b)-LightRay.x(a))*t;
            points[k+1]=LightRay.y(a)+(LightRay.y(b)-LightRay.y(a))*t+offsetY;
            points[k+2]=LightRay.z(a)+(LightRay.z(b)-LightRay.z(a))*t+offsetZ;
            points[k+3]=ray.quarters()*.25f*(.78f+.22f*gain);
            int rgb=switch(ray.tint()){
                case FIRE -> 0xff5816;
                case ICE -> 0x24edff;
                case STORM -> 0x5689ff;
                case ARCANE -> 0xb36aff;
                case SUN -> 0xffbf45;
                case BLOOD -> 0xff305c;
            };
            colors[k]=(rgb>>16)/255f;
            colors[k+1]=(rgb>>8&255)/255f;
            colors[k+2]=(rgb&255)/255f;
            colors[k+3]=gain*(flight==0?.94f:.8f);
        }
        if(n==0)reset();
        return n;
    }
}
