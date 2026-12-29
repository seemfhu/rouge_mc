package io.embercrypt.mixin;
import io.embercrypt.client.VaultView;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=Frustum.class,remap=false)
abstract class VaultFrustum {
    // With parallel sides, backing up the camera never widens the frustum.
    @Inject(method="m_194441_",at=@At("HEAD"),cancellable=true)
    private void embercrypt$parallel(int size,CallbackInfoReturnable<Frustum> ci){
        if(VaultView.active())ci.setReturnValue((Frustum)(Object)this);
    }
}
