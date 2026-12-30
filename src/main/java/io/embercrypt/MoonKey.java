package io.embercrypt;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;

/** A reusable alternative to /ember enter. Right-clicking never spends the key or moves equipment. */
final class MoonKey extends Item {
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,"embercrypt");
    static final RegistryObject<MoonKey> KEY=ITEMS.register("moon_key",MoonKey::new);
    static final RegistryObject<Item> CASKET=ITEMS.register("water_casket",()->new Item(new Item.Properties()));
    static void register(){ITEMS.register(FMLJavaModLoadingContext.get().getModEventBus());}
    private MoonKey(){super(new Item.Properties().m_41487_(1));}
    @Override public InteractionResultHolder<ItemStack> m_7203_(Level level,Player user,InteractionHand hand){
        var held=user.m_21120_(hand);
        if(user instanceof ServerPlayer p&&held.m_41720_()==this)EmberCrypt.enter(p);
        return InteractionResultHolder.m_19090_(held);
    }
    @Override public void m_7373_(ItemStack stack,Level level,List<Component> text,TooltipFlag flag){
        text.add(Component.m_237115_("item.embercrypt.moon_key.tip"));
    }
}
