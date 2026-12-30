package io.embercrypt;

import io.embercrypt.api.ActionFXBridge.Kind;
import io.redspace.ironsspellbooks.particle.BlastwaveParticleOptions;
import io.redspace.ironsspellbooks.particle.EnderSlashParticleOptions;
import io.redspace.ironsspellbooks.particle.FlameStrikeParticleOptions;
import io.redspace.ironsspellbooks.particle.TraceParticleOptions;
import io.redspace.ironsspellbooks.particle.ZapParticleOption;
import io.redspace.ironsspellbooks.registries.SoundRegistry;
import io.redspace.ironsspellbooks.util.ParticleHelper;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;

/**
 * Iron's particle providers animate these in world space. No spell cast,
 * camera manipulation, block edits, targets, hit events or secondary entities.
 */
final class IronSchoolResonanceFX {
    static void particles(ServerPlayer p,Kind kind,double x,double y,double z,double dx,double dz,float r){
        var w=p.m_284548_();
        switch(kind){
            case SLASH,RETURN -> {
                // Iron's five-tick blade includes a native curved ember trail.
                // Size is the half-width of the sword hitbox at this Edge rank.
                boolean back=kind==Kind.RETURN;
                float half=max(.65f,min(2.4f,1.6f+.4f*(r-6)));
                double offset=back?r:0,sign=back?-1:1;
                blade(w,x+dx*offset,y+.82,z+dz*offset,dx*sign,dz*sign,half,max(.08,(r-half)/5));
            }
            case SWEEP -> {
                blade(w,x,y+.74,z,dx,dz,min(2.6f,r*.73f),.09);
                blade(w,x,y+.74,z,-dx,-dz,min(2.6f,r*.73f),.09);
                ring(w,x,y,z,r,.77f,.53f,1);
            }
            case CLEAVE -> {
                ring(w,x,y,z,r,1,.68f,.25f);
                ring(w,x,y+.08,z,r*.82f,1,.96f,.7f);
                burst(w,ParticleHelper.FIERY_SPARKS,x,y+.28,z,12,.45,.12);
            }
            case BLAST,PYRE -> {
                ring(w,x,y,z,r,1,.31f,.06f);
                burst(w,ParticleHelper.FIERY_SPARKS,x,y+.42,z,12,.35,.16);
                if(kind==Kind.PYRE){
                    float scale=min(.77f,r/4.6f);
                    for(int side:new int[]{-1,1}){
                        var arc=new FlameStrikeParticleOptions((float)dx*side,0,(float)dz*side,side<0,false,scale);
                        w.m_8767_(arc,x,y+.42,z,1,0,0,0,0);
                    }
                }else burst(w,ParticleHelper.FIERY_SMOKE,x,y+.59,z,4,.25,.04);
            }
            case SHATTER -> {
                ring(w,x,y,z,r,.52f,.84f,1);
                burst(w,ParticleHelper.SNOW_DUST,x,y+.35,z,9,.4,.12);
                for(int i=0;i<4;i++){
                    double a=PI*.5*i+atan2(dz,dx);
                    trace(w,x,y+.47,z,x+r*cos(a),y+.9,z+r*sin(a),.56f,.95f,1);
                }
            }
            case OVERLOAD,FROST_STORM -> {
                boolean hot=kind==Kind.OVERLOAD;
                ring(w,x,y,z,r,hot?1:.32f,hot?.45f:.79f,hot?.1f:1);
                burst(w,hot?ParticleHelper.FIERY_SPARKS:ParticleHelper.SNOWFLAKE,x,y+.52,z,12,.48,.13);
                // Display arcs only. Damage and target selection belong to the reaction.
                for(int i=0;i<3;i++){
                    double a=atan2(dz,dx)+2*PI*i/3;
                    Vec3 end=new Vec3(x+r*.89*cos(a),y+.3,z+r*.89*sin(a));
                    w.m_8767_(new ZapParticleOption(end),x,y+.85,z,1,0,0,0,0);
                }
            }
            case STEAM -> {
                ring(w,x,y,z,r,.74f,.91f,1);
                ring(w,x,y+.07,z,r*.65f,1,.58f,.23f);
                burst(w,ParticleHelper.SNOW_DUST,x,y+.58,z,8,.44,.11);
                burst(w,ParticleHelper.FIERY_SPARKS,x,y+.3,z,6,.24,.09);
            }
            case SUNDER -> {
                for(int sign:new int[]{-1,1})
                    trace(w,x,y+.93,z,x+sign*dz,y+1.74,z-sign*dx,1,.7f,.19f);
                burst(w,ParticleHelper.FIERY_SPARKS,x,y+.91,z,6,.2,.085);
            }
            case SIPHON -> {
                trace(w,x,y+.85,z,p.m_20185_(),p.m_20186_()+1,p.m_20189_(),1,.11f,.28f);
                burst(w,ParticleHelper.SIPHON,x,y+.82,z,6,.19,.06);
            }
            case VOLLEY -> {
                for(int i=-1;i<=1;i++){
                    double a=atan2(dz,dx)+i*.19,d=min(3,r);
                    trace(w,x,y+1.32,z,x+d*cos(a),y+1.32,z+d*sin(a),1,.88f,.44f);
                }
            }
            case PULSE,ECHO,NOVA -> {
                boolean nova=kind==Kind.NOVA,echo=kind==Kind.ECHO;
                ring(w,x,y,z,r,echo?.38f:.79f,echo?.91f:.51f,1);
                if(nova)ring(w,x,y+.12,z,r*.7f,.9f,.8f,1);
                burst(w,echo?ParticleHelper.WISP:ParticleHelper.UNSTABLE_ENDER,x,y+.59,z,nova?14:7,.32,.095);
            }
        }
    }

    private static void burst(ServerLevel w,ParticleOptions particle,double x,double y,double z,int n,double spread,double speed){
        w.m_8767_(particle,x,y,z,n,spread,spread*.55,spread,speed);
    }
    private static void ring(ServerLevel w,double x,double y,double z,float radius,float red,float green,float blue){
        w.m_8767_(new BlastwaveParticleOptions(red,green,blue,radius),x,y+.15,z,1,0,0,0,0);
    }
    // A count of zero sends a single directed particle. A positive count would randomize its motion.
    private static void blade(ServerLevel w,double x,double y,double z,double dx,double dz,float half,double speed){
        var slash=new EnderSlashParticleOptions((float)dx,0,(float)dz,(float)dz*.16f,1,(float)-dx*.16f,half/3.25f);
        w.m_8767_(slash,x,y,z,0,dx,0,dz,speed);
    }
    private static void trace(ServerLevel w,double x,double y,double z,double tx,double ty,double tz,float red,float green,float blue){
        var ray=new TraceParticleOptions((float)tx,(float)ty,(float)tz,red,green,blue);
        w.m_8767_(ray,x,y,z,0,tx-x,ty-y,tz-z,1d/7);
    }

    static void sound(ServerLevel w,Kind kind,double x,double y,double z){
        var ref=switch(kind){
            case SLASH,RETURN -> SoundRegistry.SHADOW_SLASH;
            case CLEAVE -> SoundRegistry.EARTHQUAKE_IMPACT;
            case BLAST,PYRE -> SoundRegistry.FIRE_IMPACT;
            case SHATTER -> SoundRegistry.ICE_IMPACT;
            case OVERLOAD -> SoundRegistry.SHOCKWAVE_CAST;
            case FROST_STORM -> SoundRegistry.SMALL_LIGHTNING_STRIKE;
            case STEAM -> SoundRegistry.FORCE_IMPACT;
            case ECHO,NOVA -> SoundRegistry.ARCANE_IMPACT;
            default -> null; // Frequent accents share the existing weapon sound.
        };
        if(ref!=null&&ref.isPresent())w.m_6263_(null,x,y,z,ref.get(),SoundSource.PLAYERS,.32f,kind==Kind.RETURN?1.27f:1.05f);
    }
}
