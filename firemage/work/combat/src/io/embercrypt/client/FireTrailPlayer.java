package io.embercrypt.client;

import io.embercrypt.FireTrails;
import io.embercrypt.VaultNet.Frame;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** Display-only. The server has already resolved hits and any chained effects.
 * Keep the full native smoke plume off repeated sub-explosions and scorch ticks. */
final class FireTrailPlayer {
    private static boolean tried;
    private static Method explosion;
    private static int cool;
    private FireTrailPlayer(){}
    static void reset(){
        FireTrails.clear();
        FireAreaFX.reset();
        FireProjectileFX.tick(false);
        cool=0;
    }
    private static void blast(FireTrails.Trace s){
        if(cool>0)return;
        var p=Minecraft.m_91087_().f_91074_;
        if(p==null||Math.abs(p.m_20185_()-s.x())>32||Math.abs(p.m_20189_()-s.z())>32)return;
        if(!tried){
            tried=true;
            try{
                explosion=Class.forName("io.redspace.ironsspellbooks.player.ClientSpellCastHelper")
                    .getMethod("handleClientboundFieryExplosion",Vec3.class,float.class);
            }catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){}
        }
        // BLAST already supplied the native shockwave or its fallback.
        if(explosion==null)return;
        try{
            explosion.invoke(null,new Vec3(s.x(),s.y(),s.z()),(float)s.id());
            cool=10;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError badApi){explosion=null;}
    }
    static void tick(Frame f){
        FireProjectileFX.tick(true);
        FireAreaFX.begin(f);
        boolean combat=f.phase()==io.embercrypt.Journey.Phase.COMBAT.ordinal();
        if(cool>0)cool--;
        for(var batch=FireTrails.poll();batch!=null;batch=FireTrails.poll()){
            if(f.origin()!=batch.origin()||f.room()!=batch.room()||f.node()!=batch.node())continue;
            for(var s:batch.traces()){
                if(!combat&&s.kind()!=FireTrails.PROMOTION)continue;
                switch(s.kind()){
                case FireTrails.ASH -> FireProjectileFX.embers(s.x(),s.y(),s.z(),s.id()>>>7,(s.id()&127)/128.);
                case FireTrails.BLAST -> blast(s);
                case FireTrails.ORB -> FireProjectileFX.orb(s.id()>>>8,(s.id()&255)/64f,
                    s.x0(),s.y0(),s.z0(),s.x(),s.y(),s.z());
                case FireTrails.ARROW,FireTrails.SMALL,FireTrails.LARGE,FireTrails.MAGMA ->
                    FireProjectileFX.sample(s.id(),s.kind()==FireTrails.MAGMA?3:s.kind(),s.x0(),s.y0(),s.z0(),s.x(),s.y(),s.z());
                default -> FireAreaFX.accept(s);
                }
            }
        }
        FireAreaFX.advance();
    }
}
