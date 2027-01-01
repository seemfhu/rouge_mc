package io.embercrypt.mixin;
import io.embercrypt.client.EncoreView;
import io.embercrypt.client.VaultView;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
@Mixin(value=GameRenderer.class,remap=false)
abstract class EncoreLens {
    @Inject(method="m_253088_",at=@At("HEAD"),cancellable=true)
    private void embercrypt$encoreLens(double fov,CallbackInfoReturnable<Matrix4f> ci){
        if(!EncoreView.active())return;
        float a=VaultView.aspect(),h=.5f*EncoreView.height(a),w=a*h;
        ci.setReturnValue(new Matrix4f().setOrtho(-w,w,-h,h,.05f,256));
    }
    @Inject(method={"m_109120_","m_109138_","m_109117_"},at=@At("HEAD"),cancellable=true)
    private void embercrypt$encoreStable(CallbackInfo ci){if(EncoreView.active())ci.cancel();}
}
