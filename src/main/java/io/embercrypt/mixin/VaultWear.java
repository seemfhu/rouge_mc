package io.embercrypt.mixin;

import io.embercrypt.DamageRules;
import io.embercrypt.Wardrobe;
import java.util.function.Consumer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only water armor and the exact weapon used in an automatic swing are protected. */
@Mixin(value=ItemStack.class,remap=false)
public abstract class VaultWear {
    @Inject(method="m_41622_(ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
            at=@At("HEAD"),cancellable=true)
    private void embercrypt$keepEdge(int amount,LivingEntity actor,Consumer<?> onBreak,CallbackInfo ci){
        if(amount<=0)return;
        ItemStack stack=(ItemStack)(Object)this;
        if(DamageRules.keepsEdge(actor,stack)||Wardrobe.armor(actor,stack))ci.cancel();
    }
}
