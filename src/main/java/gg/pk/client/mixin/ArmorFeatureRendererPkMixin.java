package gg.pk.client.mixin;

import gg.pk.client.config.PkConfig;
import gg.pk.client.oldanim.OldAnim;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.ArmorFeatureRenderer;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Old animations, armour flash: armour turns red with the body while hurt (1.8 look). */
@Mixin(ArmorFeatureRenderer.class)
public class ArmorFeatureRendererPkMixin {
    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/client/render/entity/state/BipedEntityRenderState;FF)V",
            at = @At("HEAD"), require = 0)
    private void pk$flashOn(MatrixStack m, VertexConsumerProvider vcp, int light, BipedEntityRenderState state, float a, float b, CallbackInfo ci) {
        OldAnim.armorFlash = OldAnim.on() && PkConfig.get().oldArmorFlash && state.hurt;
    }

    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/client/render/entity/state/BipedEntityRenderState;FF)V",
            at = @At("RETURN"), require = 0)
    private void pk$flashOff(MatrixStack m, VertexConsumerProvider vcp, int light, BipedEntityRenderState state, float a, float b, CallbackInfo ci) {
        OldAnim.armorFlash = false;
    }
}
