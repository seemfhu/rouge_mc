package io.embercrypt.mixin;
import io.embercrypt.client.EncoreView;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=MouseHandler.class,remap=false)
abstract class EncoreMouse {
    @Shadow private double f_91516_;
    @Shadow private double f_91517_;
    @Inject(method="m_91523_",at=@At("HEAD"))
    private void embercrypt$encorePointer(CallbackInfo ci){
        if(EncoreView.pointer(f_91516_,f_91517_)){ f_91516_=f_91517_=0; }
    }
}
