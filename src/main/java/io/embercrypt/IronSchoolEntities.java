package io.embercrypt;

import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import io.redspace.ironsspellbooks.entity.spells.ChainLightning;
import io.redspace.ironsspellbooks.entity.spells.WitherSkullProjectile;
import io.redspace.ironsspellbooks.entity.spells.ball_lightning.BallLightning;
import io.redspace.ironsspellbooks.entity.spells.blood_needle.BloodNeedle;
import io.redspace.ironsspellbooks.entity.spells.blood_slash.BloodSlashProjectile;
import io.redspace.ironsspellbooks.entity.spells.comet.Comet;
import io.redspace.ironsspellbooks.entity.spells.fire_arrow.FireArrowProjectile;
import io.redspace.ironsspellbooks.entity.spells.firebolt.FireboltProjectile;
import io.redspace.ironsspellbooks.entity.spells.guiding_bolt.GuidingBoltProjectile;
import io.redspace.ironsspellbooks.entity.spells.ice_block.IceBlockProjectile;
import io.redspace.ironsspellbooks.entity.spells.icicle.IcicleProjectile;
import io.redspace.ironsspellbooks.entity.spells.lightning_lance.LightningLanceProjectile;
import io.redspace.ironsspellbooks.entity.spells.magic_arrow.MagicArrowProjectile;
import io.redspace.ironsspellbooks.entity.spells.magic_missile.MagicMissileProjectile;
import io.redspace.ironsspellbooks.entity.spells.poison_arrow.PoisonArrow;
import io.redspace.ironsspellbooks.entity.spells.small_magic_arrow.SmallMagicArrow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;

/** Optional 3.16.4 entity factories. No book, synthetic cast event, or client-supplied ID. */
final class IronSchoolEntities {
    // A separate cloud would survive the tracked arrow and bypass room/owner checks.
    private static final class VaultPoison extends PoisonArrow {
        VaultPoison(Level level,LivingEntity owner){super(level,owner);}
        @Override public void createPoisonCloud(Vec3 location){}
    }

    static AbstractMagicProjectile automatic(ServerPlayer p,Mob target,Awakening.Shot s){
        var world=p.m_284548_();
        AbstractMagicProjectile q=switch(s.form()){
            case MISSILE -> new MagicMissileProjectile(world,p);
            case ARROW -> new MagicArrowProjectile(world,p);
            case CASCADE -> {
                var comet=new Comet(world,p);
                comet.setExplosionRadius(Awakening.Shot.RADIUS);
                yield comet;
            }
        };
        if(q.m_19749_()!=p)throw new IllegalStateException("Unexpected book projectile owner");
        q.setDamage(s.damage());
        q.m_6034_(s.x(),s.y(),s.z());
        q.m_20242_(true);
        q.setHomingTarget(target);
        double x=target.m_20185_()-s.x(),y=(target.m_20186_()+target.m_20188_())*.5-s.y(),z=target.m_20189_()-s.z();
        double scale=s.form().speed/max(.001,sqrt(x*x+y*y+z*z));
        q.m_146922_((float)toDegrees(atan2(x,z)));
        q.m_146926_((float)toDegrees(atan2(y,hypot(x,z))));
        q.m_20334_(x*scale,y*scale,z*scale);
        return q;
    }

    static AbstractMagicProjectile create(ServerPlayer p,Mob victim,FormationEffects.Shot s){
        var level=p.m_284548_();
        AbstractMagicProjectile q=switch(s.type()){
            case COMET -> {
                var comet=new Comet(level,p);
                comet.setExplosionRadius(s.radius()>0?s.radius():2.5f);
                yield comet;
            }
            case ARROW -> new SmallMagicArrow(level,p);
            case LANCE_BOLT -> new LightningLanceProjectile(level,p);
            case BLADE -> new BloodSlashProjectile(level,p);
            case THORN -> {
                var thorn=new BloodNeedle(level,p);
                thorn.setZRot((float)toDegrees(atan2(s.vx(),s.vz())));
                yield thorn;
            }
            case SEEKER -> new MagicArrowProjectile(level,p);
            case ICE -> new IcicleProjectile(level,p);
            case LIGHT -> new GuidingBoltProjectile(level,p);
            case CHAIN -> {
                var chain=new ChainLightning(level,p,victim);
                chain.range=s.reach()>0?s.reach():5;
                chain.maxConnections=s.connections()>0?s.connections():3;
                chain.maxConnectionsPerWave=1;
                yield chain;
            }
            case SKULL -> new WitherSkullProjectile(level,p);
            case ORB -> new BallLightning(level,p);
            case VENOM -> new VaultPoison(level,p);
            case FLAME -> {
                // In 3.16.4 this arrow deals area damage without a terrain explosion.
                var arrow=new FireArrowProjectile(level,p);
                arrow.setExplosionRadius(s.radius()>0?s.radius():3f);
                yield arrow;
            }
            case FALL -> {
                var ice=new IceBlockProjectile(level,p,victim);
                ice.setAirTime(6);
                yield ice;
            }
            case SPARK -> new FireboltProjectile(level,p);
        };
        if(q.m_19749_()!=p)throw new IllegalStateException("Unexpected projectile owner");
        q.setDamage(s.damage());
        // ChainLightning starts on its first victim and runs the arc simulation itself.
        if(s.type()!=FormationEffects.Missile.CHAIN){
            var a=s.from();
            q.m_6034_(a.x(),a.y(),a.z());
            q.m_20242_(true);
            if(s.type()==FormationEffects.Missile.FALL){
                // IceBlockProjectile follows its target during air time and accelerates down itself.
                q.m_20334_(0,0,0);
                return q;
            }
            if(s.tracking()||s.type()==FormationEffects.Missile.LIGHT)q.setHomingTarget(victim);
            q.m_146922_((float)toDegrees(atan2(-s.vx(),s.vz())));
            q.m_146926_((float)toDegrees(atan2(-s.vy(),hypot(s.vx(),s.vz()))));
            // Velocity in blocks/tick. SmallMagicArrow and the other families scale shoot() differently.
            q.m_20334_(s.vx(),s.vy(),s.vz());
        }
        return q;
    }
}
