package io.embercrypt.mixin;

import io.embercrypt.DamageRules;
import java.util.function.Consumer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Leave armor, other hands, tools and all ordinary attacks alone. */
@Mixin(value=ItemStack.class,remap=false)
public abstract class VaultWear {
    @Inject(method="m_41622_(ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
            at=@At("HEAD"),cancellable=true)
    private void embercrypt$keepEdge(int amount,LivingEntity actor,Consumer<?> onBreak,CallbackInfo ci){
        if(amount>0&&DamageRules.keepsEdge(actor,(ItemStack)(Object)this))ci.cancel();
    }
}
