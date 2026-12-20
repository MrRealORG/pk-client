package gg.pk.legacy.mixin;

import gg.pk.legacy.r3.R3;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Dynamic FPS on 1.8.9: lowers the frame cap in the background / when minimised (never raises it). */
@Mixin(MinecraftClient.class)
public abstract class R3ClientMixin {
    @Inject(method = "getMaxFramerate", at = @At("RETURN"), cancellable = true)
    private void pk$cap(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(R3.frameCap(cir.getReturnValue()));
    }

    /** Vanilla only syncs when the option is below "unlimited"; sync whenever our cap is lower. */
    @Inject(method = "isFramerateValid", at = @At("RETURN"), cancellable = true)
    private void pk$valid(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && R3.frameCap(gg.pk.legacy.r3.R3Rules.UNLIMITED) < gg.pk.legacy.r3.R3Rules.UNLIMITED) cir.setReturnValue(true);
    }
}
