package io.embercrypt.mixin;

import io.embercrypt.Wardrobe;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Filter player-initiated mutations only. No redirects of Inventory.setItem,
 * take, add or drop that could discard an item or duplicate its capabilities. */
@Mixin(value=ServerGamePacketListenerImpl.class,remap=false)
public abstract class VaultInventory {
    @Shadow @Final private MinecraftServer f_9745_;
    @Shadow public ServerPlayer f_9743_;
    @Unique private long embercrypt$nextRefresh;

    // Handlers first run on Netty, where vanilla queues a second invocation.
    // Do not consult player/world state or suppress that handoff on the I/O thread.
    @Unique private boolean embercrypt$locked(){
        return f_9745_.m_18695_()&&Wardrobe.locked(f_9743_);
    }
    @Unique private void embercrypt$deny(CallbackInfo ci){
        ci.cancel();
        long stamp=f_9743_.m_284548_().m_46467_()+1;
        // Correct predicted client state at most once per tick, even while
        // dragging over many slots. Both the cursor and slot contents matter.
        if(embercrypt$nextRefresh!=stamp){
            embercrypt$nextRefresh=stamp;
            if(f_9743_.f_36096_!=null)f_9743_.f_36096_.m_182423_();
            Wardrobe.syncHand(f_9743_);
        }
    }

    @Inject(method={
        "m_5914_(Lnet/minecraft/network/protocol/game/ServerboundContainerClickPacket;)V",
        "m_6557_(Lnet/minecraft/network/protocol/game/ServerboundContainerButtonClickPacket;)V",
        "m_7191_(Lnet/minecraft/network/protocol/game/ServerboundPlaceRecipePacket;)V",
        "m_5964_(Lnet/minecraft/network/protocol/game/ServerboundSetCreativeModeSlotPacket;)V",
        "m_7965_(Lnet/minecraft/network/protocol/game/ServerboundPickItemPacket;)V",
        "m_6829_(Lnet/minecraft/network/protocol/game/ServerboundEditBookPacket;)V"
    },at=@At("HEAD"),cancellable=true,require=6)
    private void embercrypt$menu(CallbackInfo ci){
        if(embercrypt$locked())embercrypt$deny(ci);
    }

    @Inject(method="m_7502_(Lnet/minecraft/network/protocol/game/ServerboundPlayerActionPacket;)V",
            at=@At("HEAD"),cancellable=true)
    private void embercrypt$action(ServerboundPlayerActionPacket packet,CallbackInfo ci){
        if(!embercrypt$locked())return;
        var action=packet.m_134285_();
        if(action==ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND||
            action==ServerboundPlayerActionPacket.Action.DROP_ITEM||
            action==ServerboundPlayerActionPacket.Action.DROP_ALL_ITEMS)embercrypt$deny(ci);
    }

    @Inject(method="m_7798_(Lnet/minecraft/network/protocol/game/ServerboundSetCarriedItemPacket;)V",
            at=@At("HEAD"),cancellable=true)
    private void embercrypt$hotbar(ServerboundSetCarriedItemPacket packet,CallbackInfo ci){
        if(embercrypt$locked()&&packet.m_134498_()!=f_9743_.m_150109_().f_35977_){
            ci.cancel();
            Wardrobe.syncHand(f_9743_);
        }
    }
}
