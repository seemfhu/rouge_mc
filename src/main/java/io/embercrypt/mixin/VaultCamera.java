package io.embercrypt.mixin;
import io.embercrypt.client.VaultView;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=Camera.class,remap=false)
abstract class VaultCamera {
    @Shadow private boolean f_90560_; // detached
    @Shadow protected abstract void m_90572_(float yaw,float pitch);
    @Shadow protected abstract void m_90581_(Vec3 pos);
    @Inject(method="m_90575_",at=@At("TAIL"))
    private void embercrypt$follow(BlockGetter region,Entity focus,boolean third,boolean inverse,float partial,CallbackInfo callback){
        if(!VaultView.active()||focus==null){io.embercrypt.client.QuayRise.reset();return;}
        f_90560_=true;
        m_90572_(VaultView.YAW,VaultView.PITCH);
        double dist=26,rad=Math.toRadians(VaultView.PITCH);
        double axis=dist*Math.cos(rad)/Math.sqrt(2);
        Vec3 eye=focus.m_20299_(partial);
        var center=VaultView.follow(focus,eye.f_82479_,eye.f_82480_-.46,eye.f_82481_);
        var pos=new Vec3(center.x()+axis,center.y()+dist*Math.sin(rad),center.z()+axis);
        m_90581_(pos);
        io.embercrypt.client.QuayRise.frame(center,pos.f_82479_,pos.f_82480_,pos.f_82481_);
    }
}
