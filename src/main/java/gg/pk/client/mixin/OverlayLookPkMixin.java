package gg.pk.client.mixin;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Low Fire (first-person fire overlay sits lower) and Clear Water (no underwater texture). Look only. */
@Mixin(InGameOverlayRenderer.class)
public class OverlayLookPkMixin {
    @Inject(method = "renderFireOverlay", at = @At("HEAD"))
    private static void pk$lowFireStart(MatrixStack matrices, VertexConsumerProvider vcp, CallbackInfo ci) {
        matrices.push();
        if (PkConfig.get().lowFire) matrices.translate(0f, -PkConfig.get().lowFireAmount / 100f * 0.6f, 0f);
    }

    @Inject(method = "renderFireOverlay", at = @At("RETURN"))
    private static void pk$lowFireEnd(MatrixStack matrices, VertexConsumerProvider vcp, CallbackInfo ci) {
        matrices.pop();
    }

    @Inject(method = "renderUnderwaterOverlay", at = @At("HEAD"), cancellable = true)
    private static void pk$clearWater(MinecraftClient mc, MatrixStack matrices, VertexConsumerProvider vcp, CallbackInfo ci) {
        if (PkConfig.get().clearWater) ci.cancel();
    }
}
