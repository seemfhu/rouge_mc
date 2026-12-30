package io.embercrypt;

import io.embercrypt.mixin.VaultInventory;
import java.util.Arrays;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import static io.embercrypt.CombatTest.check;
import static net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.*;

/** Run the packet callbacks against doubles, separately from Mixin weaving. */
public final class WardrobeTest {
    private static final class Server extends MinecraftServer {
        boolean main=true;
        @Override public boolean m_18695_(){return main;}
    }
    private static final class Callback extends CallbackInfo {
        boolean cancelled;
        @Override public void cancel(){cancelled=true;}
    }
    private static final class Listener extends VaultInventory {
        private void shadow(String name,Object value)throws Exception{
            var field=VaultInventory.class.getDeclaredField(name);
            field.setAccessible(true);field.set(this,value);
        }
        boolean filter(String hook,Object packet)throws Exception{
            var callback=new Callback();
            var method=packet==null?VaultInventory.class.getDeclaredMethod("embercrypt$"+hook,CallbackInfo.class):
                VaultInventory.class.getDeclaredMethod("embercrypt$"+hook,packet.getClass(),CallbackInfo.class);
            method.setAccessible(true);
            var injection=method.getAnnotation(Inject.class);
            check(injection.cancellable()&&injection.method().length==(packet==null?6:1),"handler bindings");
            if(packet==null)method.invoke(this,callback);else method.invoke(this,packet,callback);
            return callback.cancelled;
        }
    }
    public static void main(String[] args)throws Exception{
        RuntimeTest.main(args);
        var p=new RuntimeTest.Player();
        p.f_8906_=new ServerGamePacketListenerImpl();
        p.f_36096_=p.f_36095_=new InventoryMenu();
        var inventory=p.m_150109_();
        inventory.f_35977_=3;
        Arrays.setAll(inventory.items,i->new ItemStack(i+1,1,1));
        var before=inventory.items.clone();
        var listener=new Listener();var server=new Server();
        listener.shadow("f_9745_",server);
        server.main=false;
        check(!listener.filter("menu",null),"network thread leaves scheduling to vanilla");
        listener.shadow("f_9743_",p);server.main=true;
        check(!listener.filter("menu",null)&&!Wardrobe.armor(p,before[38]),"normal inventory outside");
        p.place=RuntimeTest.vault;
        check(!Wardrobe.locked(p),"legacy campaign");
        var water=new BlessingCritTest.Water(){
            public java.util.List<net.minecraft.server.level.ServerPlayer> m_6907_(){return java.util.List.of(p);}
        };
        water.id=RuntimeTest.vault.id;p.place=water;
        check(Wardrobe.locked(p)&&EmberCrypt.current(water)==null,"safe before first tick, no world construction");
        check(EmberCrypt.session(water).modern()&&Wardrobe.locked(p),"modern campaign");
        for(int i=0;i<41;i++)check(Wardrobe.armor(p,before[i])==(i>=36&&i<40),"worn slot "+i);
        check(!Wardrobe.armor(p,before[36].m_41777_()),"not an identical copy");
        check(!Wardrobe.armor(new LivingEntity(),before[38]),"non-player items");
        check(listener.filter("menu",null)&&p.f_36096_.fullUpdates==1,"menu and carried stack resync");
        for(var action:ServerboundPlayerActionPacket.Action.values()){
            boolean blocked=action==DROP_ITEM||action==DROP_ALL_ITEMS||action==SWAP_ITEM_WITH_OFFHAND;
            check(listener.filter("action",new ServerboundPlayerActionPacket(action))==blocked,action.name());
        }
        check(p.f_36096_.fullUpdates==1,"one correction for a drag in one tick");
        water.time++;
        check(listener.filter("menu",null)&&p.f_36096_.fullUpdates==2,"next tick correction");
        check(listener.filter("hotbar",new ServerboundSetCarriedItemPacket(1))&&
            ((ClientboundSetCarriedItemPacket)p.f_8906_.last).slot==3,"refuse and resync scroll");
        check(!listener.filter("hotbar",new ServerboundSetCarriedItemPacket(3)),"no response loop");
        var item=new PlayerInteractEvent.RightClickItem(){public Player getEntity(){return p;}};
        var feed=new PlayerInteractEvent.EntityInteract(){public Player getEntity(){return p;}};
        var target=new PlayerInteractEvent.EntityInteractSpecific(){public Player getEntity(){return p;}};
        var start=new LivingEntityUseItemEvent.Start(){public LivingEntity getEntity(){return p;}};
        Wardrobe.item(item);Wardrobe.entity(feed);Wardrobe.specific(target);Wardrobe.start(start);
        check(item.isCanceled()&&feed.isCanceled()&&target.isCanceled()&&start.isCanceled(),"use and equip");
        var tick=new TickEvent.LevelTickEvent();tick.level=water;tick.phase=TickEvent.Phase.START;
        var extra=new AbstractContainerMenu();
        p.f_36096_=extra;Wardrobe.closeExtras(tick);
        check(p.f_36096_==extra,"external menus may finish initialization");
        tick.phase=TickEvent.Phase.END;Wardrobe.closeExtras(tick);
        check(p.f_36096_==p.f_36095_,"close external menus");
        p.place=RuntimeTest.over;p.f_36096_=extra;Wardrobe.closeExtras(tick);
        item.setCanceled(false);Wardrobe.item(item);
        check(p.f_36096_==extra&&!item.isCanceled()&&!Wardrobe.armor(p,before[36]),"automatic release on exit");
        check(!listener.filter("action",new ServerboundPlayerActionPacket(DROP_ITEM)),"discard after exit");
        check(Arrays.equals(inventory.items,before)&&inventory.f_35977_==3,"no inventory rewriting");
        System.out.println("Pass: server inventory filters, thread handoff, scroll, drop, swap, crafting, use, menus, armor, reconnect and exit.");
    }
}
