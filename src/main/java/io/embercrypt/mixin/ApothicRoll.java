package io.embercrypt.mixin;

import io.embercrypt.CritTrace;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optional hook for the server-side crit calculation in AttributesLib 1.20.1. */
@Pseudo
@Mixin(targets="dev.shadowsoffire.attributeslib.impl.AttributeEvents",remap=false)
public abstract class ApothicRoll {
    @Inject(method="apothCriticalStrike(Lnet/minecraftforge/event/entity/living/LivingHurtEvent;)V",
            at=@At("HEAD"),require=0)
    private void embercrypt$before(LivingHurtEvent event,CallbackInfo ci){
        CritTrace.beforeRoll(event);
    }
    @Inject(method="apothCriticalStrike(Lnet/minecraftforge/event/entity/living/LivingHurtEvent;)V",
            at=@At("RETURN"),require=0)
    private void embercrypt$after(LivingHurtEvent event,CallbackInfo ci){
        CritTrace.afterRoll(event);
    }
}
