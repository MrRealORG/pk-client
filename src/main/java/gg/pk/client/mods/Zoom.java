package gg.pk.client.mods;

import gg.pk.client.config.PkConfig;
import gg.pk.client.util.Ease;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;

/**
 * Hold the zoom key (C) to zoom in (x2..x10, set in the Zoom module); scroll while zooming to go closer or further.
 * Smooth unless turned off or Reduce motion is on. The mouse slows down with the zoom when "Calmer mouse" is on.
 */
public final class Zoom {
    public static KeyBinding key;
    /** Toggle mode: zoom stays on until the key is pressed again. */
    private static boolean toggled;
    private static float target = -1f;
    private static float current = 1f;
    private static long last = System.nanoTime();

    private Zoom() {}

    public static boolean active() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!PkConfig.get().zoom || key == null || mc.player == null) { toggled = false; return false; }
        if (PkConfig.get().zoomToggle) {
            while (key.wasPressed()) toggled = !toggled;
            return toggled && mc.currentScreen == null;
        }
        toggled = false;
        return key.isPressed() && mc.currentScreen == null;
    }

    private static float base() { return PkConfig.get().zoomLevel; }

    public static float factor() {
        long now = System.nanoTime();
        long dtMs = Math.max(0, (now - last) / 1_000_000L);
        last = now;
        if (target < 0) target = base();
        boolean on = active();
        float want = on ? target : 1f;
        PkConfig c = PkConfig.get();
        if (c.reduceMotion || !c.zoomSmooth) current = want;
        else current = Ease.approach(current, want, Math.min(dtMs, 100), 110f);
        if (!on && Math.abs(current - 1f) < 0.01f) { current = 1f; target = base(); }
        return current;
    }

    /** What the mouse movement is divided by: the current zoom when "Calmer mouse" is on, else 1. */
    public static double sensitivityDivisor() {
        if (!PkConfig.get().zoomSensitivity || current <= 1.01f) return 1.0;
        return current;
    }

    /** Scroll while zooming. Returns true when the scroll was used. */
    public static boolean scroll(double amount) {
        if (!active() || !PkConfig.get().zoomScroll) return false;
        if (target < 0) target = base();
        target = Math.max(1.5f, Math.min(30f, target * (amount > 0 ? 1.25f : 0.8f)));
        return true;
    }
}
