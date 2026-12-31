package io.embercrypt.mixin;

import io.embercrypt.FireFoodRule;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The dungeon already feeds players. Pause vanilla hunger processing in this dimension only.
 * Other healing paths (kill effects, rest stations, potions) never go through FoodData.tick.
 */
@Mixin(value=FoodData.class,remap=false)
public abstract class FireFood {
    @Shadow private float f_38698_;
    @Shadow private int f_38699_;

    @Inject(method="m_38710_(Lnet/minecraft/world/entity/player/Player;)V",
            at=@At("HEAD"),cancellable=true,require=1)
    private void embercrypt$rest(Player owner,CallbackInfo ci){
        if(!FireFoodRule.inVault(owner))return;
        f_38698_=0; // do not carry sprint exhaustion into the overworld
        f_38699_=0;
        ci.cancel();
    }
}
