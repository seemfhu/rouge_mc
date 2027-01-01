package io.embercrypt.mixin;
import io.embercrypt.client.EncoreView;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(value=Frustum.class,remap=false)
abstract class EncoreFrustum {
    @Inject(method="m_194441_",at=@At("HEAD"),cancellable=true)
    private void embercrypt$encoreFrustum(int d, CallbackInfoReturnable<Frustum> ci){
        if(EncoreView.active())ci.setReturnValue((Frustum)(Object)this);
    }
}
