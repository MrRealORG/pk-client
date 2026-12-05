package gg.pk.client.mixin;

import gg.pk.client.config.PkConfig;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Fog;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Clear Water: under water the fog starts later and ends at your render distance. Look only. */
@Mixin(BackgroundRenderer.class)
public class WaterFogPkMixin {
    @Inject(method = "applyFog", at = @At("RETURN"), cancellable = true)
    private static void pk$clearWater(Camera camera, BackgroundRenderer.FogType type, Vector4f color, float viewDistance,
                                      boolean thickenFog, float tickDelta, CallbackInfoReturnable<Fog> cir) {
        if (!PkConfig.get().clearWater || camera.getSubmersionType() != CameraSubmersionType.WATER) return;
        Fog f = cir.getReturnValue();
        if (f == null) return;
        float end = Math.max(f.end(), viewDistance * 0.85f);
        cir.setReturnValue(new Fog(Math.max(f.start(), end * 0.25f), end, f.shape(), f.red(), f.green(), f.blue(), f.alpha()));
    }
}
