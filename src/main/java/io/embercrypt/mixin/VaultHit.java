package io.embercrypt.mixin;

import io.embercrypt.DungeonHit;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only answer the cooldown query. Keep the original source, tags, armor and hit events. */
@Mixin(value=DamageSource.class,remap=false)
public abstract class VaultHit implements DungeonHit {
    @Unique private boolean embercrypt$rapidHit;

    @Override public void embercrypt$rapid(boolean active){embercrypt$rapidHit=active;}

    @Inject(method="m_269533_(Lnet/minecraft/tags/TagKey;)Z",at=@At("HEAD"),cancellable=true)
    private void embercrypt$cooldown(TagKey<DamageType> tag,CallbackInfoReturnable<Boolean> result){
        if(embercrypt$rapidHit&&DungeonHit.COOLDOWN.equals(tag))result.setReturnValue(true);
    }
}
