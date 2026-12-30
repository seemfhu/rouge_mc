package io.embercrypt;

import java.util.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.registries.ForgeRegistries;
import static io.embercrypt.CombatTest.*;
import static io.embercrypt.BlessingCritTest.*;

/** Test the callback boundaries with the real water controller and Forge event doubles.
 * A delayed number queue may drain several hits from the same player in a different order. */
public final class CritTraceTest {
    private static Marked guard(Water world,int id){
        var r=EmberCrypt.session(world);
        var m=new Marked(id,2,r.id(),true){
            public Set<String> m_19880_(){return Set.of(tag,"ec_run_"+r.origin,"ec_node_"+r.node());}
        };
        m.world=world;world.guards.add(m);return m;
    }
    private static LivingHurtEvent roll(Mob victim,DamageSource source,float mult){
        var hurt=new LivingHurtEvent(victim,source,10);
        DamageRules.scale(hurt);
        // Other modifications above and below AttributesLib are NOT crits.
        hurt.setAmount(hurt.getAmount()*1.20f);
        CritTrace.beforeRoll(hurt);
        hurt.setAmount(hurt.getAmount()*mult);
        CritTrace.afterRoll(hurt);
        hurt.setAmount(hurt.getAmount()*1.25f);
        return hurt;
    }
    private static LivingDamageEvent damage(Mob victim,DamageSource source,float amount){
        var event=new LivingDamageEvent(victim,source,amount);
        CritTrace.settle(event);return event;
    }
    private static void endTick(){
        var end=new TickEvent.ServerTickEvent();end.phase=TickEvent.Phase.END;CritTrace.cleanup(end);
    }
    private static void probeHooks(Mob m,DamageSource source)throws Exception{
        // Reflectively invoke the actual optional callbacks without requiring either target mod.
        var mix=new io.embercrypt.mixin.ApothicRoll(){};
        var cls=io.embercrypt.mixin.ApothicRoll.class;
        var cb=org.spongepowered.asm.mixin.injection.callback.CallbackInfo.class;
        var before=cls.getDeclaredMethod("embercrypt$before",LivingHurtEvent.class,cb);
        var after=cls.getDeclaredMethod("embercrypt$after",LivingHurtEvent.class,cb);
        var display=io.embercrypt.mixin.ImpactCrit.class.getDeclaredMethod("embercrypt$factor",float.class,LivingDamageEvent.class,float.class);
        before.setAccessible(true);after.setAccessible(true);display.setAccessible(true);
        var event=new LivingHurtEvent(m,source,8);
        DamageRules.scale(event);before.invoke(mix,event,null);
        event.setAmount(event.getAmount()*1.75f);after.invoke(mix,event,null);
        var finalHit=damage(m,source,3);
        approx((float)display.invoke(null,0f,finalHit,0f),1.75f);
        approx(finalHit.getAmount(),3);
    }
    public static void main(String[] args)throws Exception{
        ForgeRegistries.ATTRIBUTES=key->switch(key.toString()){
            case "attributeslib:crit_chance" -> CriticalTest.CHANCE;
            case "attributeslib:crit_damage" -> CriticalTest.DAMAGE;
            default -> null;
        };
        RuntimeTest.main(args);new EmberCrypt();
        var world=new Water();world.id=RuntimeTest.vault.id;
        var p=new Fighter();p.place=world;p.x=.5;p.y=97;p.z=.5;
        var raid=Raid.of(p);var kit=raid.kit;kit.blessings.activate(Weapon.SWORD);
        kit.blessings.add(Blessings.Card.POWER);kit.blessings.add(Blessings.Card.CHANCE);
        kit.blessings.add(Blessings.Card.CRIT);Criticals.apply(p,kit,true);
        var m=guard(world,1);var other=guard(world,2);
        var sword=new Direct(p);
        var bow=arrow(p,new Arrow(world,p));
        var spell=Elements.source(p,Skill.ARCANE);
        var shock=Elements.source(p,Skill.LIGHTNING);
        probeHooks(m,sword);
        for(var src:List.of(sword,bow,spell,shock)){
            var first=roll(m,src,1.75f);
            approx(first.getAmount(),10*1.12f*1.20f*1.75f*1.25f);
            var critical=damage(m,src,2);
            roll(m,src,1);var plain=damage(m,src,7);
            roll(m,src,2.5f);var scripted=damage(m,src,8);
            endTick();
            approx(CritTrace.display(plain,0),0);
            approx(CritTrace.display(scripted,3),3);
            approx(CritTrace.display(critical,0),1.75f);
            approx(CritTrace.display(critical,0),0);
            approx(critical.getAmount(),2);
        }
        check(raid.feedback.crits==9&&raid.feedback.hits==13&&raid.feedback.nativeChecks==13&&raid.feedback.forwarded==9,"crit diagnostics");
        check(CritTrace.status(p,raid).contains("13.00%")&&CritTrace.status(p,raid).contains("1.75"),"current attributes");
        // Simultaneous targets and secondary damage on the same target.
        roll(m,spell,2.25f);roll(other,spell,1.5f);roll(m,shock,1.75f);
        var a=damage(other,spell,1);var b=damage(m,shock,1);var c=damage(m,spell,1);
        endTick();approx(CritTrace.display(c,0),2.25f);approx(CritTrace.display(b,0),1.75f);
        approx(CritTrace.display(a,0),1.5f);
        // An absorbed hit, a canceled hit and an unrelated world must not leak any multiplier.
        roll(m,spell,2.5f);endTick();approx(CritTrace.display(damage(m,spell,3),0),0);
        roll(m,spell,2).setCanceled(true);approx(CritTrace.display(damage(m,spell,2),0),0);
        roll(m,sword,2);var vetoed=damage(m,sword,4);vetoed.setCanceled(true);
        approx(CritTrace.display(vetoed,0),0);
        roll(m,spell,2);roll(m,spell,1);approx(CritTrace.display(damage(m,spell,3),0),0);
        p.place=RuntimeTest.over;roll(m,bow,2);approx(CritTrace.display(damage(m,bow,2),0),0);
        p.place=world;
        // No AttributesLib. The one fallback roll drives both damage and display.
        var fallback=new LivingHurtEvent(m,spell,10);
        float factor=Criticals.fallback(108,25,7);
        CritTrace.track(fallback,raid.feedback,false,factor);
        CritTrace.beforeRoll(fallback);fallback.setAmount(130);CritTrace.afterRoll(fallback);
        approx(CritTrace.display(damage(m,spell,8),0),factor);
        System.out.println("Pass (crit event doubles): native hook boundaries, melee, arrows, spell and proc hits, one fallback roll, scripted precedence, event identity, deferred drains, absorption and vetoes.");
    }
}
