package gg.pk.legacy.mixin;

import gg.pk.legacy.mods.ClickCounter;
import gg.pk.legacy.mods.Features;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KeyBinding.class)
public abstract class KeyBindingMixin {
    /** Counts real mouse clicks for CPS (mouse buttons are codes -100 and -99). Counting only. */
    @Inject(method = "onKeyPressed", at = @At("HEAD"))
    private static void pk$click(int code, CallbackInfo ci) {
        if (MinecraftClient.getInstance().currentScreen != null) return;
        long now = System.currentTimeMillis();
        if (code == -100) ClickCounter.LEFT.click(now);
        else if (code == -99) ClickCounter.RIGHT.click(now);
    }

    /** Toggle sprint / sneak: the vanilla key reads as held while the toggle is on (same as holding it). */
    @Inject(method = "isPressed", at = @At("RETURN"), cancellable = true)
    private void pk$toggle(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options == null) return;
        Object self = this;
        if (self == mc.options.sprintKey && Features.sprintHeld()) cir.setReturnValue(true);
        else if (self == mc.options.sneakKey && Features.sneakHeld()) cir.setReturnValue(true);
    }
}
