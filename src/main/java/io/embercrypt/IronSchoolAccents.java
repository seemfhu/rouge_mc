package io.embercrypt;

import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import io.redspace.ironsspellbooks.entity.spells.firebolt.FireboltProjectile;
import io.redspace.ironsspellbooks.entity.spells.icicle.IcicleProjectile;
import io.redspace.ironsspellbooks.entity.spells.guiding_bolt.GuidingBoltProjectile;
import io.redspace.ironsspellbooks.entity.spells.magic_missile.MagicMissileProjectile;
import io.redspace.ironsspellbooks.util.ParticleHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import static java.lang.Math.*;

/** Iron renders and resolves the bolt. Restrict native collision before it can
 * apply fire, freeze or a mark to a spectator, an ally or an unrelated guard. */
final class IronSchoolAccents {
    static AbstractMagicProjectile make(ServerPlayer owner,Mob target,Skill kind,float damage,Mob origin){
        var world=owner.m_284548_();
        AbstractMagicProjectile bolt=switch(kind){
            case FIRE -> new FireboltProjectile(world,owner){
                @Override protected boolean m_5603_(Entity e){return e==target&&super.m_5603_(e);}
            };
            case ICE -> new IcicleProjectile(world,owner){
                @Override protected boolean m_5603_(Entity e){return e==target&&super.m_5603_(e);}
            };
            case HOLY -> new GuidingBoltProjectile(world,owner){
                @Override protected boolean m_5603_(Entity e){return e==target&&super.m_5603_(e);}
            };
            case ARCANE -> new MagicMissileProjectile(world,owner){
                @Override protected boolean m_5603_(Entity e){return e==target&&super.m_5603_(e);}
            };
            default -> throw new IllegalArgumentException(kind.toString());
        };
        if(bolt.m_19749_()!=owner)throw new IllegalStateException("Unexpected bonus projectile owner");
        // Refraction starts at the last enemy, yet every projectile belongs to the diver.
        double x=origin==null?owner.m_20185_():origin.m_20185_();
        double y=origin==null?owner.m_20188_()-.12:(origin.m_20186_()+origin.m_20188_())*.5;
        double z=origin==null?owner.m_20189_():origin.m_20189_();
        double side=kind==Skill.FIRE?.37:kind==Skill.ICE?-.37:0;
        double dx=target.m_20185_()-x,dz=target.m_20189_()-z;
        double offset=side/max(.5,hypot(dx,dz));
        x+=offset*dz;z-=offset*dx;
        dx=target.m_20185_()-x;dz=target.m_20189_()-z;
        double dy=(target.m_20186_()+target.m_20188_())*.5-y;
        if(abs(dx)+abs(dy)+abs(dz)<.001){y+=.3;dy=-.3;}
        double speed=kind==Skill.ARCANE?1.85:kind==Skill.ICE?1.6:1.45;
        double scale=speed/sqrt(dx*dx+dy*dy+dz*dz);
        bolt.setDamage(damage);
        bolt.m_6034_(x,y,z);
        bolt.m_20242_(true);
        bolt.setHomingTarget(target);
        bolt.m_146922_((float)toDegrees(atan2(dx,dz)));
        bolt.m_146926_((float)toDegrees(atan2(dy,hypot(dx,dz))));
        bolt.m_20334_(dx*scale,dy*scale,dz*scale);
        return bolt;
    }

    // Keep the exact combat area and timing for sweeps, shatters, blasts and DoT.
    static boolean particles(ServerPlayer p,Skill kind,double x,double y,double z,int count){
        var particle=switch(kind){
            case FIRE -> ParticleHelper.FIERY_SPARKS;
            case ICE -> ParticleHelper.SNOWFLAKE;
            case LIGHTNING -> ParticleHelper.ELECTRICITY;
            case HOLY,ARCANE -> ParticleHelper.WISP;
            default -> null;
        };
        if(particle==null)return false;
        p.m_284548_().m_8767_(particle,x,y,z,count,.14,.14,.14,.035);
        return true;
    }
}
