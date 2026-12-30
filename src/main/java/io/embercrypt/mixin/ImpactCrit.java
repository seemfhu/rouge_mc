package io.embercrypt.mixin;

import io.embercrypt.CritTrace;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Amend a missing multiplier in place. Do not switch the global capture mode or emit a second hit. */
@Pseudo
@Mixin(targets="io.github.seemfhu.impactnumbers.ImpactNumbers",remap=false)
public abstract class ImpactCrit {
    @ModifyVariable(method="queueHit(Lnet/minecraftforge/event/entity/living/LivingDamageEvent;F)V",
            at=@At("HEAD"),argsOnly=true,ordinal=0,require=0)
    private static float embercrypt$factor(float original,LivingDamageEvent event,float supplied){
        return CritTrace.display(event,original);
    }
}
