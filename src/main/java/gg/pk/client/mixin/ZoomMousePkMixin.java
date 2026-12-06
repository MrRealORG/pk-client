package gg.pk.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import gg.pk.client.config.PkConfig;
import gg.pk.client.mods.Zoom;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Zoom: calmer mouse while zoomed (turn speed follows the zoom) and optional cinematic camera while zoomed. */
@Mixin(Mouse.class)
public class ZoomMousePkMixin {
    @ModifyExpressionValue(method = "updateMouse", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/option/GameOptions;smoothCameraEnabled:Z"), require = 0)
    private boolean pk$cinematic(boolean original) {
        return original || (PkConfig.get().zoomCinematic && Zoom.active());
    }

    @ModifyArg(method = "updateMouse", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"), index = 0, require = 0)
    private double pk$yaw(double v) { return v / Zoom.sensitivityDivisor(); }

    @ModifyArg(method = "updateMouse", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"), index = 1, require = 0)
    private double pk$pitch(double v) { return v / Zoom.sensitivityDivisor(); }
}
