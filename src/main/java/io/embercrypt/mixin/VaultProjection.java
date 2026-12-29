package io.embercrypt.mixin;
import io.embercrypt.client.VaultView;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=GameRenderer.class,remap=false)
abstract class VaultProjection {
    @Inject(method="m_253088_",at=@At("HEAD"),cancellable=true)
    private void embercrypt$ortho(double fov,CallbackInfoReturnable<Matrix4f> result){
        if(!VaultView.active())return;
        float halfY=VaultView.halfHeight();
        float halfX=halfY*VaultView.aspect();
        result.setReturnValue(new Matrix4f().setOrtho(-halfX,halfX,-halfY,halfY,.05f,180f));
    }
    @Inject(method={"m_109120_","m_109138_","m_109117_"},at=@At("HEAD"),cancellable=true)
    private void embercrypt$stable(CallbackInfo ci){
        if(VaultView.active())ci.cancel();
    }
}
