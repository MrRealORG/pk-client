package gg.pk.client.mixin;

import gg.pk.client.hud.Cps;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts mouse presses in game for CPS, and lets the mouse wheel adjust zoom while zooming. */
@Mixin(Mouse.class)
public class MouseMixin {
    @Inject(method = "onMouseButton", at = @At("HEAD"))
    private void pk$countClick(long window, int button, int action, int mods, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (action == 1 && mc.currentScreen == null && window == mc.getWindow().getHandle()) Cps.click(button);
        if (window == mc.getWindow().getHandle()) gg.pk.client.mods.KeySounds.onMouse(action);
    }

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void pk$zoomScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.currentScreen == null && vertical != 0 && gg.pk.client.mods.Zoom.scroll(vertical)) ci.cancel();
    }
}
