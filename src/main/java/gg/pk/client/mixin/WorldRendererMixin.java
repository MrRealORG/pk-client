package gg.pk.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import gg.pk.client.config.PkConfig;
import gg.pk.client.mods.Crosshair;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Block outline: PK's colour for the box around the block you look at. "Thick" reuses Minecraft's own
 * high-contrast outline pass (a wider line under the normal one), drawn in your colour instead of black.
 */
@Mixin(WorldRenderer.class)
public class WorldRendererMixin {
    @ModifyArg(method = "renderTargetBlockOutline", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/WorldRenderer;drawBlockOutline(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;Lnet/minecraft/entity/Entity;DDDLnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;I)V"),
            index = 8)
    private int pk$outlineColour(int color) {
        return Crosshair.outlineColor(color);
    }

    @ModifyExpressionValue(method = "renderTargetBlockOutline", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/option/SimpleOption;getValue()Ljava/lang/Object;"))
    private Object pk$thickOutline(Object highContrast) {
        PkConfig c = PkConfig.get();
        return c.blockOutlineCustom && c.blockOutlineThick ? Boolean.TRUE : highContrast;
    }
}
