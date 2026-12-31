package io.embercrypt.client;

import io.embercrypt.FireCasting.Pose;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/** A private visual emitter per continuous cast. Never insert or tick the projectile
 * in a world. Iron's normal server tick has its own damage and block ignition. */
final class FireBreathFX {
    private static final String IRON="io.redspace.ironsspellbooks.";
    private static final SoundEvent SOUND=SoundEvent.m_262824_(new ResourceLocation("irons_spellbooks","loop.fire_breath"));
    private static Constructor<?> factory;
    private static Method emit;
    private static ParticleOptions flame;
    private static boolean resolved;
    private Object jet;
    private int age;

    private static void resolve(){
        if(resolved)return;
        resolved=true;
        try{
            var type=Class.forName(IRON+"entity.spells.fire_breath.FireBreathProjectile");
            emit=type.getMethod("spawnParticles");
            factory=type.getConstructor(Level.class,LivingEntity.class);
        }catch(ClassNotFoundException ignored){return;}
        catch(ReflectiveOperationException|LinkageError|RuntimeException e){disable(e);return;}
        try{
            flame=(ParticleOptions)Class.forName(IRON+"util.ParticleHelper").getField("FIRE").get(null);
        }catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){}
    }
    private static void disable(Throwable error){
        factory=null;
        System.getLogger("EmberCrypt").log(System.Logger.Level.WARNING,
            "Fire Breath visual bridge unavailable, using client flame stream.",error);
    }
    private boolean stream(ClientLevel level,AbstractClientPlayer actor,float yaw){
        if(factory==null)return false;
        // The orthographic controller can face the closest foe, while the server
        // deliberately centres the cone between two foes. Only the emitter reads
        // this alignment; restore the camera and player angles even if a mod fails.
        float oldYaw=actor.m_146908_(),oldPitch=actor.m_146909_();
        try{
            if(jet==null)jet=factory.newInstance(level,actor);
            actor.m_146922_(yaw);
            actor.m_146926_(0);
            emit.invoke(jet);
            return true;
        }catch(ReflectiveOperationException|LinkageError|RuntimeException e){
            jet=null;disable(e);return false;
        }finally{
            actor.m_146922_(oldYaw);
            actor.m_146926_(oldPitch);
        }
    }
    void tick(AbstractClientPlayer actor,Pose pose){
        var mc=Minecraft.m_91087_();
        double dist=actor.m_20280_(mc.f_91074_);
        if(dist>40*40)return;
        boolean remote=actor!=mc.f_91074_,distant=dist>18*18;
        resolve();
        boolean directed=pose.cone()!=0;
        float yaw=directed?pose.yaw():actor.m_146908_();
        int reach=directed?pose.range():9,half=directed?pose.half():30;
        // The native emitter uses the owner's current look vector and a tight
        // plume. Sweep two flanking lanes through the rest of the cone. Even the
        // widest 150-degree talent needs at most three emitter calls per tick.
        double phase=(age*.61803398875)%1;
        boolean nativeStream=stream(mc.f_91073_,actor,yaw);
        if(nativeStream&&half>30&&!distant){
            float offset=(float)((half-9)*(.32+.68*phase));
            if(!remote||(age&1)==0)stream(mc.f_91073_,actor,yaw-offset);
            if(!remote||(age&1)!=0)stream(mc.f_91073_,actor,yaw+offset);
        }
        if(nativeStream&&!remote&&age%10==0)mc.f_91074_.m_5496_(SOUND,.55f,1);
        age++;
        // Keep Iron's muzzle and particle type. Stratified directions fill
        // gaps even while turning. The longer-range version also carries fire
        // into the last six blocks rather than only widening the muzzle.
        int wings=half<=30?0:half<=45?4:half<=60?8:10;
        int far=reach>9?10:0;
        if(nativeStream&&wings+far==0)return;
        ParticleOptions type=nativeStream&&flame!=null?flame:ParticleTypes.f_123744_;
        int count=wings+far+(nativeStream?0:8);
        if(distant)count=Math.max(3,count/3);
        else if(remote&&count>8)count=(count+8)/2;
        var rng=ThreadLocalRandom.current();
        double center=Math.toRadians(yaw+90),spread=Math.toRadians(half);
        double x=actor.m_20185_(),z=actor.m_20189_();
        double y=actor.m_20186_()+(actor.m_20188_()-actor.m_20186_())*.9;
        for(int i=0;i<count;i++){
            double fraction=(i+rng.nextDouble())/count;
            double a=center+spread*(2*fraction-1),dx=Math.cos(a),dz=Math.sin(a);
            boolean extend=far>0&&((i+age)&1)==0;
            double muzzle=1.6;
            if(extend)muzzle+=Math.min(8,age*.72)*rng.nextDouble(.6,1);
            double velocity=(reach-muzzle)*rng.nextDouble(.052,.092);
            mc.f_91073_.m_7106_(type,x+dx*muzzle+rng.nextDouble(-.15,.15),
                y+rng.nextDouble(-.15,.15),z+dz*muzzle+rng.nextDouble(-.15,.15),
                dx*velocity,rng.nextDouble(-.095,.095),dz*velocity);
        }
    }
}
