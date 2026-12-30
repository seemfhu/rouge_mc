package io.embercrypt.mixin;

import io.embercrypt.client.QuayRise;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Optional vanilla terrain path. A replacement renderer may omit this call. */
@Mixin(value=LevelRenderer.class,remap=false)
abstract class VaultChunkOffset {
    @ModifyArg(method="m_172993_(Lnet/minecraft/client/renderer/RenderType;Lcom/mojang/blaze3d/vertex/PoseStack;DDDLorg/joml/Matrix4f;)V",
        at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/shaders/Uniform;m_5889_(FFF)V"),index=1,require=0)
    private float embercrypt$height(float x,float y,float z){
        return QuayRise.offset(x,y,z);
    }
}
