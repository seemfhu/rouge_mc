package io.embercrypt;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import static io.embercrypt.Relics.*;
import static java.lang.Math.*;

/** Blessings scale the original player-owned damage event. Only a scoped melee
 * attack or tracked arrow can trigger a weapon proc, never its secondary damage. */
@Mod.EventBusSubscriber(modid="embercrypt")
public final class DamageRules {
    private static final String MARK="embercrypt:auto_arrow";
    record Hit(CombatStats stats,int room,int origin,int node,int smith,int relics,boolean critical){
        static Hit roll(CombatStats s,Kit k,Journey run,int roll){
            boolean legacyCrit=!k.blessings.active()&&!s.apothic()&&roll<s.crit();
            return new Hit(s,run.id(),run.origin,run.node(),k.smith,k.relics,legacyCrit);
        }
        float damage(float amount,float healthFraction){
            if(!(amount>0)||!Float.isFinite(amount))return 0;
            float hit=CombatStats.boost(stats.weapon()==Weapon.BOW?amount:max(5,amount),smith,relics,stats.style());
            if(stats.weapon()==Weapon.AXE&&healthFraction>=1)hit*=1.35f;
            if(healthFraction<=.5f&&FINISH.owned(relics))hit*=1.5f;
            if(critical)hit*=stats.multiplier()/100f;
            return hit;
        }
        float heal(float amount,float hp){return min(2,max(0,min(hp,amount))*stats.drain()/100f);}
    }
    private static final class Swing {
        final ServerPlayer player;
        final Mob target;
        final Hit hit;
        DamageSource primary;
        Swing(ServerPlayer player,Mob target,Hit hit){
            this.player=player;this.target=target;this.hit=hit;
        }
    }
    private record Flight(Hit hit,long tick){}
    private static final ThreadLocal<Swing> ACTIVE=new ThreadLocal<>();
    // No level, owner or projectile in values. An orphan reloaded from disk is inert.
    private static final Map<Arrow,Flight> FLIGHTS=new WeakHashMap<>();
    static void mark(Arrow arrow,Hit h,long time){
        arrow.getPersistentData().m_128405_(MARK,1);FLIGHTS.put(arrow,new Flight(h,time));
    }
    static void strike(ServerPlayer p,Mob target,Hit hit){
        var previous=ACTIVE.get();
        ACTIVE.set(new Swing(p,target,hit));
        try{p.m_5706_(target);}
        finally{if(previous==null)ACTIVE.remove();else ACTIVE.set(previous);}
    }
    private static boolean marked(Entity e){
        return e instanceof Arrow a&&a.getPersistentData().m_128441_(MARK);
    }
    private static boolean melee(DamageSource s){
        var swing=ACTIVE.get();
        return swing!=null&&(swing.primary==null||swing.primary==s)&&!(s instanceof Elements)
                &&s.m_7639_()==swing.player&&s.m_7640_()==swing.player;
    }
    private static Hit allowed(DamageSource s,LivingEntity victim){
        if(!(victim instanceof Mob mob)||!(s.m_7639_() instanceof ServerPlayer p)||!Raid.valid(p)
            ||p.m_284548_()!=mob.m_9236_())return null;
        Hit h;
        if(melee(s)){
            var swing=ACTIVE.get();
            if(swing.target!=mob)return null;
            h=swing.hit;
        }else if(s.m_7640_() instanceof Arrow a&&marked(a)){
            var flight=FLIGHTS.get(a);
            if(flight==null||p.m_284548_().m_46467_()-flight.tick>40)return null;
            h=flight.hit;
            var run=EmberCrypt.session(p.m_284548_());
            if(run.id()!=h.room||run.origin!=h.origin||run.node()!=h.node||run.phase()!=Journey.Phase.COMBAT)return null;
        }else return null;
        var active=EmberCrypt.current(p.m_284548_());
        if(active!=null&&Moon.city(active.atlas())&&(active.node()!=h.node||!Encounter.tagged(mob,active)))return null;
        return mob.m_19880_().contains("ec_guard_"+h.room)?h:null;
    }
    private static boolean pulseAllowed(DamageSource source,LivingEntity target){
        if(!(target instanceof Mob mob)||!(source.m_7639_() instanceof ServerPlayer p)
                ||!Raid.valid(p)||mob.m_9236_()!=p.m_284548_())return false;
        Journey run=EmberCrypt.session(p.m_284548_());
        return run.phase()==Journey.Phase.COMBAT&&mob.m_19880_().contains("ec_guard_"+run.id())
                &&(!Moon.city(run.atlas())||Encounter.tagged(mob,run));
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void protect(LivingAttackEvent e){
        var source=e.getSource();
        // Recheck on every victim, including reused sources. Native spell flights
        // are authorized separately at NORMAL, after this reset.
        DungeonHit.set(source,false);
        // Stepping off the court cancels telegraphs. Do not allow safe shots from a bridge.
        if(e.getEntity() instanceof Mob defender&&source.m_7639_() instanceof ServerPlayer owner
            &&EmberCrypt.vault(owner.m_284548_())&&owner.m_284548_()==defender.m_9236_()
            &&Bestiary.identify(defender.m_19880_())!=null){
            Journey run=EmberCrypt.session(owner.m_284548_());
            if(!Encounter.tagged(defender,run)||run.phase()!=Journey.Phase.COMBAT||!Encounter.inCourt(run,owner)){
                e.setCanceled(true);return;
            }
        }
        boolean pulse=source instanceof Elements;
        if(!pulse&&!melee(source)&&!marked(source.m_7640_()))return;
        boolean authorized=pulse?pulseAllowed(source,e.getEntity()):allowed(source,e.getEntity())!=null;
        if(!authorized){
            e.setCanceled(true);
            return;
        }
        // AttributesLib creates extra fire/cold/health hits at LOWEST during the
        // same swing. Those still benefit from blessings, but cannot proc echo.
        if(melee(source))ACTIVE.get().primary=source;
        DungeonHit.set(source,true);
    }
    // Hold attack bonuses until the incoming event has a real player source. Applies
    // after native weapon scaling, including the optional crit and projectile pipelines.
    @SubscribeEvent(priority=EventPriority.LOW) public static void punish(LivingHurtEvent e){
        if(!(e.getEntity() instanceof Mob mob)||!(e.getSource().m_7639_() instanceof ServerPlayer p)
                ||!Raid.valid(p)||p.m_284548_()!=mob.m_9236_()||!(e.getAmount()>0))return;
        Journey run=EmberCrypt.session(p.m_284548_());
        if(run.phase()==Journey.Phase.COMBAT&&Encounter.tagged(mob,run)
            &&run.encounter.exposed(mob)&&Encounter.inCourt(run,p))e.setAmount(e.getAmount()*1.25f);
    }
    // Resolve base power before Apothic Attributes handles its own critical strike at HIGH.
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void scale(LivingHurtEvent e){
        var s=e.getSource();
        if(!(s.m_7639_() instanceof ServerPlayer p)||!(e.getEntity() instanceof Mob mob)
                ||!Raid.valid(p)||mob.m_9236_()!=p.m_284548_()||!(e.getAmount()>0)||!Float.isFinite(e.getAmount()))return;
        var raid=Raid.of(p);
        var blessings=raid.kit.blessings;
        if(blessings.active()){
            var run=EmberCrypt.current(p.m_284548_());
            if(run==null||run.phase()!=Journey.Phase.COMBAT||!Encounter.tagged(mob,run)||!Encounter.inCourt(run,p))return;
            boolean nativeRoll=Criticals.present(p);
            float factor=1;
            if(!nativeRoll&&blessings.critChance()>0)
                factor=Criticals.fallback(blessings.critChance(),blessings.critDamage(),ThreadLocalRandom.current().nextInt(100));
            e.setAmount(e.getAmount()*blessings.power()*factor);
            CritTrace.track(e,raid.feedback,nativeRoll,factor);
            return;
        }
        if(!melee(s)&&!marked(s.m_7640_()))return;
        var hit=allowed(s,mob);
        if(hit!=null)e.setAmount(hit.damage(e.getAmount(),mob.m_21223_()/max(.01f,mob.m_21233_())));
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void landed(LivingDamageEvent e){
        var s=e.getSource();if(!melee(s)&&!marked(s.m_7640_()))return;
        var m=e.getEntity();var hit=allowed(s,m);
        if(hit==null||!(e.getAmount()>0))return;
        var p=(ServerPlayer)s.m_7639_();
        float heal=hit.heal(e.getAmount(),m.m_21223_());
        if(heal>0&&p.m_21223_()<p.m_21233_())p.m_5634_(heal);
        var raid=Raid.of(p);
        if(raid.kit.blessings.active()){
            raid.echo(p,(Mob)m,hit.stats().weapon(),e.getAmount());
        }else{
            raid.skills.effects.stars.strike(p,EmberCrypt.session(p.m_284548_()),raid.kit,(Mob)m);
            raid.skills.effects.stars.weaponHit(p,EmberCrypt.session(p.m_284548_()),raid.kit,(Mob)m,hit.stats().weapon());
            raid.skills.effects.weaponHit(p,EmberCrypt.session(p.m_284548_()),raid.kit,(Mob)m);
        }
        if(hit.critical)p.m_284548_().m_8767_(ParticleTypes.f_123797_,m.m_20185_(),m.m_20188_(),m.m_20189_(),13,.28,.26,.28,.09);
        if(s.m_7640_() instanceof Arrow arrow)FLIGHTS.remove(arrow);
    }
}
