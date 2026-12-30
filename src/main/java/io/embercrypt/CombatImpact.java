package io.embercrypt;

import io.embercrypt.VaultNet.ImpactCue;
import io.embercrypt.VaultNet.ImpactKind;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import static io.embercrypt.VaultNet.ImpactKind.*;

/** One private camera cue per player per tick, regardless of chains, splits or area size. */
@Mod.EventBusSubscriber(modid="embercrypt")
public final class CombatImpact {
    private CombatImpact(){}
    // Hold contacts only until the end of this server tick. A mod can still veto a
    // LOWEST event after us. In that case let the next strongest real hit through.
    private record Contact(LivingDamageEvent event,ImpactCue cue){}
    private static final Map<ServerPlayer,List<Contact>> pending=new IdentityHashMap<>();

    private static boolean accepted(LivingDamageEvent e){
        return !e.isCanceled()&&e.getAmount()>0&&Float.isFinite(e.getAmount());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void landed(LivingDamageEvent e){
        if(!accepted(e))return;
        var owner=e.getSource().m_7639_();
        boolean incoming=e.getEntity() instanceof ServerPlayer;
        if(!((incoming?e.getEntity():owner) instanceof ServerPlayer p)
                ||!((incoming?owner:e.getEntity()) instanceof Mob mob)
                ||!Raid.valid(p)||p.m_284548_()!=mob.m_9236_())return;
        var run=EmberCrypt.current(p.m_284548_());
        if(run==null||!run.modern()||run.phase()!=Journey.Phase.COMBAT||
                !Encounter.tagged(mob,run)||!Encounter.inCourt(run,p))return;

        ImpactKind kind;
        if(incoming){
            var foe=Bestiary.identify(mob.m_19880_());
            kind=foe!=null&&foe.rank==Bestiary.Rank.BOSS?BOSS:HURT;
        }else if(CritTrace.critical(e))kind=CRIT;
        else if(e.getAmount()>=16)kind=HEAVY;
        else if(DamageRules.melee(e.getSource())){
            kind=switch(Raid.of(p).kit.blessings.weapon()){
                case AXE -> HEAVY;
                case SWORD -> STRIKE;
                default -> LIGHT;
            };
        }else kind=LIGHT;
        double dx=mob.m_20185_()-p.m_20185_(),dz=mob.m_20189_()-p.m_20189_();
        int bearing=(int)Math.round(Math.atan2(dz,dx)*128/Math.PI)&255;
        var cue=new ImpactCue(run.origin,run.seed(),run.id(),run.node(),kind,bearing);
        pending.computeIfAbsent(p,ignored->new ArrayList<>()).add(new Contact(e,cue));
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void flush(TickEvent.ServerTickEvent tick){
        if(tick.phase!=TickEvent.Phase.END||pending.isEmpty())return;
        try{
            pending.forEach((p,hits)->{
                if(!Raid.valid(p))return;
                var r=EmberCrypt.current(p.m_284548_());
                if(r==null)return;
                Contact best=null;
                for(var hit:hits){
                    var cue=hit.cue;
                    if(!accepted(hit.event)||cue.origin()!=r.origin||cue.seed()!=r.seed()||
                            cue.room()!=r.id()||cue.node()!=r.node())continue;
                    if(best==null||cue.kind().compareTo(best.cue.kind())>0||
                            cue.kind()==best.cue.kind()&&hit.event.getAmount()>best.event.getAmount())best=hit;
                }
                if(best!=null)VaultNet.impact(p,best.cue);
            });
        }finally{pending.clear();}
    }
}
