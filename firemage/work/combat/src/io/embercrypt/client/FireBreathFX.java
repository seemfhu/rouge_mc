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
        if(actor.m_20280_(mc.f_91074_)>40*40)return;
        resolve();
        boolean directed=pose.cone()!=0;
        float yaw=directed?pose.yaw():actor.m_146908_();
        int reach=directed?pose.range():9,half=directed?pose.half():30;
        boolean nativeStream=stream(mc.f_91073_,actor,yaw);
        // Iron continuous casts repeat the sound at ten-tick intervals. Play it
        // only for the local caster so a party won't stack UI-volume sounds.
        if(nativeStream&&actor==mc.f_91074_&&age%10==0)mc.f_91074_.m_5496_(SOUND,.55f,1);
        age++;
        // Base form is the unmodified Iron stream. A bounded fringe of Iron fire
        // particles shows the extra reach/width added by dungeon talents.
        int extras=(half>30?2:0)+(reach>9?2:0);
        if(nativeStream&&(extras==0||flame==null))return;
        ParticleOptions type=nativeStream?flame:ParticleTypes.f_123744_;
        int count=nativeStream?extras:8;
        var rng=ThreadLocalRandom.current();
        double center=Math.toRadians(yaw+90),spread=Math.toRadians(half);
        double x=actor.m_20185_(),z=actor.m_20189_();
        double y=actor.m_20186_()+(actor.m_20188_()-actor.m_20186_())*.9;
        for(int i=0;i<count;i++){
            double band=nativeStream&&half>30&&i<2?rng.nextDouble(.55,1):rng.nextDouble();
            double a=center+spread*band*((i&1)==0?-1:1),dx=Math.cos(a),dz=Math.sin(a);
            double velocity=(reach-1.4)*rng.nextDouble(.075,.112);
            mc.f_91073_.m_7106_(type,x+dx*1.35,y+rng.nextDouble(-.1,.1),z+dz*1.35,
                dx*velocity,rng.nextDouble(-.065,.035),dz*velocity);
        }
    }
}
