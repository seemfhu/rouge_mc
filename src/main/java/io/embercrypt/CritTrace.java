package io.embercrypt;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

/** Metadata only. The actual damage and the emitter of the number remain unchanged. */
@Mod.EventBusSubscriber(modid="embercrypt")
public final class CritTrace {
    private CritTrace(){}

    static final class Meter {
        int hits,nativeChecks,crits,forwarded;
        float last;
        String report(){
            String factor=crits==0?"":String.format(Locale.ROOT," · 最近 ×%.2f",last);
            return "命中 "+hits+" · 神化判定 "+nativeChecks+" · 暴击 "+crits+factor+" · 跳字已接收 "+forwarded;
        }
    }
    private static final class Sample {
        final LivingHurtEvent hurt;
        final Meter meter;
        final boolean nativeRoll;
        float factor,base;
        boolean measured;
        Sample(LivingHurtEvent hurt,Meter meter,boolean nativeRoll,float factor){
            this.hurt=hurt;this.meter=meter;this.nativeRoll=nativeRoll;this.factor=factor;
        }
    }
    // A source can hit several victims. A victim can receive multiple spell hits in one tick.
    // Keep the completed event itself as the key until ImpactNumbers drains it at tick end.
    // The value deliberately holds no references to the event, player, world or damage source.
    private static final class Result {
        final Meter meter;
        final float factor;
        boolean displayed;
        Result(Meter meter,float factor){this.meter=meter;this.factor=factor;}
    }
    private static final class Ledger {
        final IdentityHashMap<DamageSource,IdentityHashMap<LivingEntity,Sample>> open=new IdentityHashMap<>();
        final WeakHashMap<LivingDamageEvent,Result> settled=new WeakHashMap<>();
    }
    private static final ThreadLocal<Ledger> LOCAL=ThreadLocal.withInitial(Ledger::new);
    private static boolean crit(float n){return Float.isFinite(n)&&n>1;}
    static void track(LivingHurtEvent hurt,Meter meter,boolean nativeRoll,float factor){
        LOCAL.get().open.computeIfAbsent(hurt.getSource(),ignored->new IdentityHashMap<>())
            .put(hurt.getEntity(),new Sample(hurt,meter,nativeRoll,factor));
    }
    private static Sample find(LivingHurtEvent hurt){
        var group=LOCAL.get().open.get(hurt.getSource());
        var sample=group==null?null:group.get(hurt.getEntity());
        return sample!=null&&sample.hurt==hurt&&sample.nativeRoll?sample:null;
    }
    // Only bracket AttributesLib's own roll. Armor, vulnerability, ordinary power
    // bonuses and other Forge listeners are outside this measurement.
    public static void beforeRoll(LivingHurtEvent hurt){
        Sample sample=find(hurt);
        if(sample!=null)sample.base=hurt.getAmount();
    }
    public static void afterRoll(LivingHurtEvent hurt){
        Sample sample=find(hurt);
        if(sample==null||sample.base<=0||!Float.isFinite(sample.base)||hurt.isCanceled())return;
        float ratio=hurt.getAmount()/sample.base;
        sample.measured=true;
        sample.factor=crit(ratio)?ratio:1;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void settle(LivingDamageEvent damage){
        var ledger=LOCAL.get();
        var group=ledger.open.get(damage.getSource());
        if(group==null)return;
        var sample=group.remove(damage.getEntity());
        if(group.isEmpty())ledger.open.remove(damage.getSource());
        if(sample==null||sample.hurt.isCanceled()||damage.isCanceled()
                ||!(damage.getAmount()>0)||!Float.isFinite(damage.getAmount()))return;
        var meter=sample.meter;
        meter.hits++;
        if(sample.measured)meter.nativeChecks++;
        if(!crit(sample.factor))return;
        meter.crits++;meter.last=sample.factor;
        ledger.settled.put(damage,new Result(meter,sample.factor));
    }
    /** A visual reader must not consume the floating number, or depend on which listener runs first. */
    static boolean critical(LivingDamageEvent event){return LOCAL.get().settled.containsKey(event);}
    /** Called inside the original queueHit. An existing script-provided crit wins. */
    public static float display(LivingDamageEvent event,float supplied){
        if(event==null)return supplied;
        var result=LOCAL.get().settled.get(event);
        if(result==null||result.displayed)return supplied;
        result.displayed=true;
        if(event.isCanceled()||!(event.getAmount()>0)||!Float.isFinite(event.getAmount()))return supplied;
        result.meter.forwarded++;
        return crit(supplied)?supplied:result.factor;
    }
    @SubscribeEvent
    public static void cleanup(TickEvent.ServerTickEvent tick){
        if(tick.phase==TickEvent.Phase.END){
            var ledger=LOCAL.get();
            // Fully absorbed or canceled hits may never issue LivingDamageEvent.
            ledger.open.clear();
            ledger.settled.size(); // purge stale weak keys, retain queued events
        }
    }
    static String status(ServerPlayer p,Raid raid){
        var b=raid.kit.blessings;
        double chance=b.critChance(),multiplier=1.5+b.critDamage()/100d;
        if(Criticals.present(p)){
            var stats=Criticals.totals(p,CombatStats.EMPTY);
            chance=stats.crit();multiplier=stats.multiplier()/100d;
        }
        return String.format(Locale.ROOT,"暴击率 %.2f%% · 暴击伤害 ×%.2f  ",chance,multiplier)+raid.feedback.report();
    }
}
