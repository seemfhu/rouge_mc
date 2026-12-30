package io.embercrypt;

import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The water campaign borrows real equipment. Refuse requests to move or use it
 * before they touch a stack. Server-side Loadout swaps and vanilla death/return
 * routines still operate on the original inventory, including mod capabilities.
 */
@Mod.EventBusSubscriber(modid="embercrypt")
public final class Wardrobe {
    private Wardrobe(){}
    private static final ResourceLocation WATER=new ResourceLocation("embercrypt","water_v2");

    public static boolean locked(ServerPlayer player){
        var level=player.m_284548_();
        if(!EmberCrypt.vault(level))return false;
        var run=EmberCrypt.current(level);
        if(run!=null)return run.modern();
        // A reconnect may send a slot selection before the first vault tick.
        // Read the campaign flag only. Never generate the world from an item hook.
        var server=level.m_7654_();
        if(server==null||!server.m_18695_())return false;
        var store=server.m_129897_();
        return store!=null&&store.m_78044_(WATER).m_128451_("layout")==9;
    }
    public static boolean armor(LivingEntity actor,ItemStack stack){
        if(!(actor instanceof ServerPlayer p)||stack.m_41619_()||!locked(p))return false;
        var bag=p.m_150109_();
        for(int slot=36;slot<40;slot++)if(bag.m_8020_(slot)==stack)return true;
        return false;
    }
    public static void syncHand(ServerPlayer p){
        int selected=p.m_150109_().f_35977_;
        if(p.f_8906_!=null&&selected>=0&&selected<9)
            p.f_8906_.m_9829_(new ClientboundSetCarriedItemPacket(selected));
    }

    // The client may have predicted an equip or consumption already.
    private static void deny(PlayerInteractEvent event){
        if(event.getEntity() instanceof ServerPlayer p&&locked(p)){
            event.setCanceled(true);
            if(p.f_36096_!=null)p.f_36096_.m_182423_();
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void item(PlayerInteractEvent.RightClickItem e){deny(e);}
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void entity(PlayerInteractEvent.EntityInteract e){deny(e);}
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void specific(PlayerInteractEvent.EntityInteractSpecific e){deny(e);}
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void start(LivingEntityUseItemEvent.Start e){
        if(e.getEntity() instanceof ServerPlayer p&&locked(p))e.setCanceled(true);
    }
    // Give external menus (including Curios) time to finish opening before
    // closing them through vanilla. Packet checks already reject all mutations.
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void closeExtras(TickEvent.LevelTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!(e.level instanceof ServerLevel level)||!EmberCrypt.vault(level))return;
        for(var p:java.util.List.copyOf(level.m_6907_())){
            if(p.f_36096_!=null&&p.f_36096_!=p.f_36095_&&p.m_6084_()&&locked(p))
                p.m_6915_();
        }
    }
}
