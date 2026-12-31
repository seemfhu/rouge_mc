package io.embercrypt;

import java.lang.reflect.Constructor;
import java.util.function.Supplier;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Only effect descriptors from the installed mod. No spell calls, entities,
 * damage handlers or rebroadcast of the old ribbon when Zap is available. */
final class FireIronEffects {
    private static final String ROOT="io.redspace.ironsspellbooks.";
    private static Constructor<?> zap;
    private static ParticleOptions electric;
    private static SoundEvent chain,ball;
    private static boolean resolved;
    private static SoundEvent sound(String field){
        try{
            Object value=Class.forName(ROOT+"registries.SoundRegistry").getField(field).get(null);
            return (SoundEvent)((Supplier<?>)value).get();
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){return null;}
    }
    private static void resolve(){
        if(resolved)return;
        resolved=true;chain=sound("CHAIN_LIGHTNING_CHAIN");ball=sound("FIREBALL_START");
        try{
            electric=(ParticleOptions)Class.forName(ROOT+"util.ParticleHelper").getField("ELECTRICITY").get(null);
            zap=Class.forName(ROOT+"particle.ZapParticleOption").getConstructor(Vec3.class);
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){zap=null;}
    }
    static void charge(ServerPlayer p){
        resolve();
        if(ball!=null)p.m_284548_().m_6263_(null,p.m_20185_(),p.m_20186_(),p.m_20189_(),ball,SoundSource.PLAYERS,.45f,1);
    }
    static boolean lightning(ServerPlayer p,Mob from,Mob to,int jump){
        resolve();
        if(zap==null||electric==null)return false;
        var src=from==null?p:from;
        double x=to.m_20185_(),y=to.m_20186_()+.9,z=to.m_20189_();
        ParticleOptions bolt;
        try{bolt=(ParticleOptions)zap.newInstance(new Vec3(x,y,z));}
        catch(ReflectiveOperationException|RuntimeException|LinkageError e){zap=null;return false;}
        var world=p.m_284548_();
        world.m_8767_(bolt,src.m_20185_(),src.m_20186_()+.9,src.m_20189_(),1,0,0,0,0);
        world.m_8767_(electric,x,y,z,10,.2,.48,.2,.1);
        if(jump==0&&chain!=null)world.m_6263_(null,x,y,z,chain,SoundSource.PLAYERS,.8f,1);
        return true;
    }
}
