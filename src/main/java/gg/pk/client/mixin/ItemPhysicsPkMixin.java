package gg.pk.client.mixin;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.ItemEntity;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Item Physics (look only): dropped items stop bobbing and spinning and lie flat on the ground, each at its own
 * fixed angle. The item entity itself is untouched; only how it is drawn changes.
 */
@Mixin(ItemEntityRenderer.class)
public class ItemPhysicsPkMixin {
    /** No bob: the vanilla translate(0, bob + lift, 0) becomes a small fixed lift. */
    @ModifyArg(method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;translate(FFF)V", ordinal = 0), index = 1)
    private float pk$noBob(float y) {
        return PkConfig.get().itemPhysics ? 0.03f : y;
    }

    /** No spin: a fixed angle per item instead of one that grows with age. */
    @Redirect(method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/ItemEntity;getRotation(FF)F"))
    private float pk$noSpin(float age, float uniqueOffset) {
        return PkConfig.get().itemPhysics ? uniqueOffset : ItemEntity.getRotation(age, uniqueOffset);
    }

    /** Lie flat. */
    @Inject(method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/ItemEntityRenderer;renderStack(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/client/render/entity/state/ItemStackEntityRenderState;Lnet/minecraft/util/math/random/Random;)V"))
    private void pk$flat(ItemEntityRenderState state, MatrixStack matrices, VertexConsumerProvider vcp, int light, CallbackInfo ci) {
        if (PkConfig.get().itemPhysics) matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90f));
    }
}
