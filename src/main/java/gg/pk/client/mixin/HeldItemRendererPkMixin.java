package gg.pk.client.mixin;

import gg.pk.client.oldanim.OldAnim;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Old (1.8) first-person animations: extra transforms right before the held item draws (look only). */
@Mixin(HeldItemRenderer.class)
public class HeldItemRendererPkMixin {
    @Inject(method = "renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ModelTransformationMode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At("HEAD"), require = 0)
    private void pk$oldPose(LivingEntity entity, ItemStack stack, ModelTransformationMode mode, boolean leftHanded,
                            MatrixStack matrices, VertexConsumerProvider vcp, int light, CallbackInfo ci) {
        OldAnim.apply(entity, stack, mode, matrices);
    }

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"), cancellable = true, require = 0)
    private void pk$hideShield(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swingProgress,
                               ItemStack item, float equipProgress, MatrixStack matrices, VertexConsumerProvider vcp, int light, CallbackInfo ci) {
        if (OldAnim.on() && OldAnim.hideOffhand(player, hand, item)) ci.cancel();
    }
}
