package io.embercrypt;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

/** Optional providers must leave damage, mana, cooldown and vetoes to the spell owner. */
interface MagicSchool {
    record Info(int rank,int mana,int cost,int remaining,boolean casting){}
    default String formations(){return "地牢元素";}
    // Only a successfully inserted root may emit copies. Never replay a veto as fallback damage.
    enum Dispatch { SENT, REJECTED, FALLBACK }
    enum Bolt { SPARK, STORM, RESONANCE }
    default boolean lightningReady(){return false;}
    default Dispatch lightning(ServerPlayer p,Journey r,Mob target,float power,int jumps,Bolt cause){return Dispatch.FALLBACK;}
    default Dispatch accent(ServerPlayer p,Journey r,Mob target,Skill element,float damage,Mob origin){return Dispatch.FALLBACK;}
    default boolean impactParticles(ServerPlayer p,Skill element,double x,double y,double z,int count){return false;}
    default Dispatch support(ServerPlayer p,Journey r,Mob target,FormationEffects.Shot shot){return Dispatch.FALLBACK;}
    default Dispatch fire(ServerPlayer p,Journey r,Mob target,Awakening.Shot shot){return Dispatch.FALLBACK;}
    default Dispatch conjure(ServerPlayer p,Journey run,Mob target,FormationEffects.Shot shot){return Dispatch.FALLBACK;}
    default boolean tremor(ServerPlayer p,double radius){return false;}
    default boolean projectiles(){return true;}
    /** null means usable. */
    String unavailable(Skill skill);
    Info inspect(ServerPlayer p,Skill skill,int base);
    void bolt(ServerPlayer p,Skill skill,Mob target,float damage,Journey run);
    boolean start(ServerPlayer p,Skill skill,int base,Mob target,Journey run);
}
