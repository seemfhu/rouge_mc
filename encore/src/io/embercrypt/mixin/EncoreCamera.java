package io.embercrypt.mixin;
import io.embercrypt.client.EncoreView;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=Camera.class,remap=false)
abstract class EncoreCamera {
    @Shadow private boolean f_90560_;
    @Shadow protected abstract void m_90572_(float yaw,float pitch);
    @Shadow protected abstract void m_90581_(Vec3 position);
    @Inject(method="m_90575_",at=@At("TAIL"))
    private void embercrypt$encoreCamera(BlockGetter w, Entity e,boolean a,boolean b,float partial,CallbackInfo ci){
        if(e==null||!EncoreView.active()) return;
        f_90560_=true;
        m_90572_(180,EncoreView.PITCH);
        m_90581_(EncoreView.eye(e,partial));
    }
}
