package io.embercrypt;

import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraftforge.event.level.*;
import net.minecraftforge.event.entity.EntityMobGriefingEvent;
import net.minecraftforge.event.entity.living.LivingDestroyBlockEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;

/** Do not change the global game mode or gamerules. World generation writes blocks directly. */
@Mod.EventBusSubscriber(modid="embercrypt")
public final class Protection {
    static boolean locked(LevelAccessor level){return level instanceof Level w&&EmberCrypt.vault(w);}
    // Stop death loot at its source. Player deaths, discarded equipment and other dimensions are untouched.
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void drops(net.minecraftforge.event.entity.living.LivingDropsEvent e){
        if(e.getEntity() instanceof net.minecraft.world.entity.Mob m&&locked(m.m_9236_()))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void experience(net.minecraftforge.event.entity.living.LivingExperienceDropEvent e){
        if(e.getEntity() instanceof net.minecraft.world.entity.Mob m&&locked(m.m_9236_()))e.setCanceled(true);
    }
    @SubscribeEvent public static void breakBlock(BlockEvent.BreakEvent e){
        if(locked(e.getLevel()))e.setCanceled(true);
    }
    @SubscribeEvent public static void place(BlockEvent.EntityPlaceEvent e){
        if(locked(e.getLevel()))e.setCanceled(true);
    }
    @SubscribeEvent public static void mining(PlayerInteractEvent.LeftClickBlock e){
        if(locked(e.getLevel()))e.setCanceled(true);
    }
    @SubscribeEvent public static void use(PlayerInteractEvent.RightClickBlock e){
        if(locked(e.getLevel()))e.setCanceled(true);
    }
    // Keep taming, feeding, saddling and bartering out of scripted encounters.
    private static void checkTarget(PlayerInteractEvent e,net.minecraft.world.entity.Entity target){
        if(locked(e.getLevel())&&target.m_19880_().stream().anyMatch(s->s.startsWith("ec_visitor_")||s.startsWith("ec_guard_")))
            e.setCanceled(true);
    }
    @SubscribeEvent public static void interact(PlayerInteractEvent.EntityInteract e){checkTarget(e,e.getTarget());}
    @SubscribeEvent public static void specific(PlayerInteractEvent.EntityInteractSpecific e){checkTarget(e,e.getTarget());}
    // A witch can drink healing potions independently of its scripted turn.
    @SubscribeEvent public static void heal(net.minecraftforge.event.entity.living.LivingHealEvent e){
        var mob=e.getEntity();
        if(!(mob instanceof net.minecraft.world.entity.Mob)||!locked(mob.m_9236_()))return;
        var kind=Bestiary.identify(mob.m_19880_());
        if(kind==Bestiary.DEEP||kind==Bestiary.BREWER)e.setCanceled(true);
    }
    @SubscribeEvent public static void bucket(PlayerInteractEvent.RightClickItem e){
        if(!locked(e.getLevel()))return;
        Item item=e.getItemStack().m_41720_();
        if(item instanceof BlockItem||item instanceof BucketItem)
            e.setCanceled(true);
    }
    @SubscribeEvent public static void blast(ExplosionEvent.Detonate e){
        if(locked(e.getLevel()))e.getAffectedBlocks().clear();
    }
    @SubscribeEvent public static void mob(EntityMobGriefingEvent e){
        if(e.getEntity()!=null&&locked(e.getEntity().m_9236_()))e.setResult(Event.Result.DENY);
    }
    @SubscribeEvent public static void destroy(LivingDestroyBlockEvent e){
        if(locked(e.getEntity().m_9236_()))e.setCanceled(true);
    }
}
