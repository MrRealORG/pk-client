package gg.pk.client.mods;

import gg.pk.client.config.PkConfig;
import gg.pk.client.util.Ease;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;

/** Hold the zoom key (C) to zoom in 4x; scroll while zooming to go closer or further. Smooth unless Reduce motion. */
public final class Zoom {
    public static KeyBinding key;
    private static float target = 4f;
    private static float current = 1f;
    private static long last = System.currentTimeMillis();

    private Zoom() {}

    public static boolean active() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return PkConfig.get().zoom && key != null && key.isPressed() && mc.currentScreen == null && mc.player != null;
    }

    public static float factor() {
        long now = System.currentTimeMillis();
        float want = active() ? target : 1f;
        if (PkConfig.get().reduceMotion) current = want;
        else current = Ease.approach(current, want, now - last, 110f);
        last = now;
        if (!active() && Math.abs(current - 1f) < 0.01f) { current = 1f; target = 4f; }
        return current;
    }

    /** Scroll while zooming. Returns true when the scroll was used. */
    public static boolean scroll(double amount) {
        if (!active() || !PkConfig.get().zoomScroll) return false;
        target = Math.max(1.5f, Math.min(30f, target * (amount > 0 ? 1.25f : 0.8f)));
        return true;
    }
}
