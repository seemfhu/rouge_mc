"""Server packet and equipment fixtures for Forge 47.x and 1.20.1 SRG."""
annotation("org.spongepowered.asm.mixin.Final","")
extend("MinecraftServer","public boolean m_18695_(){return true;}")
extend("ServerPlayer","public void m_6915_(){f_36096_=f_36095_;}")
mc("network.protocol.game.ServerboundSetCarriedItemPacket",'''
private final int slot;
public ServerboundSetCarriedItemPacket(int i){slot=i;}
public int m_134498_(){return slot;}''')
mc("network.protocol.game.ServerboundPlayerActionPacket",'''
public enum Action {START_DESTROY_BLOCK,ABORT_DESTROY_BLOCK,STOP_DESTROY_BLOCK,
    DROP_ALL_ITEMS,DROP_ITEM,RELEASE_USE_ITEM,SWAP_ITEM_WITH_OFFHAND}
private final Action action;
public ServerboundPlayerActionPacket(Action a){action=a;}
public Action m_134285_(){return action;}''')
forge("event.entity.living.LivingEntityUseItemEvent",
      "public static class Start extends LivingEntityUseItemEvent{}","class"," extends LivingEvent")

