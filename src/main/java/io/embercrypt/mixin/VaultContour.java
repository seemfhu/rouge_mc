package io.embercrypt.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import io.embercrypt.client.PlayerContour;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The skin buffer is requested after animation and the two cancellable Forge
 * events, but before the skin, armour, and held items can write any depth.
 * If a renderer replaces this call, skip just this optional effect. */
@Mixin(value=LivingEntityRenderer.class,remap=false)
abstract class VaultContour {
    @Inject(method="m_7392_(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/MultiBufferSource;m_6299_(Lnet/minecraft/client/renderer/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;"),
            require=0)
    private void embercrypt$skin(LivingEntity entity,float yaw,float partial,PoseStack pose,
                                MultiBufferSource buffers,int light,CallbackInfo ci){
        if((Object)this instanceof PlayerRenderer player)
            PlayerContour.capture(player,entity,pose,light);
    }
}
