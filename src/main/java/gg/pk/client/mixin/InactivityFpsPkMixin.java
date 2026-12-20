package gg.pk.client.mixin;

import gg.pk.client.perf.DynamicFps;
import net.minecraft.client.option.InactivityFpsLimiter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Dynamic FPS: only ever lowers the frame cap vanilla picked (background, minimised, idle). */
@Mixin(InactivityFpsLimiter.class)
public abstract class InactivityFpsPkMixin {
    @Inject(method = "update", at = @At("RETURN"), cancellable = true)
    private void pk$dynamicFps(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(DynamicFps.apply(cir.getReturnValueI()));
    }

    @Inject(method = "onInput", at = @At("HEAD"))
    private void pk$input(CallbackInfo ci) { DynamicFps.onInput(); }
}
