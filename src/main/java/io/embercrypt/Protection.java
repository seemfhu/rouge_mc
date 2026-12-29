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
