package gg.pk.client.perf;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundCategory;

/**
 * Dynamic FPS (game glue for {@link FpsRules}). Lowers the frame cap while the game is in the background, minimised
 * or idle, and can turn the sound down while you are in another window. Your own volume setting is never changed:
 * only the live master level is scaled, and it goes back the moment the game has focus again.
 */
public final class DynamicFps {
    private DynamicFps() {}

    private static volatile long lastInput = System.currentTimeMillis();
    private static float appliedVolume = 1f;
    private static int lastCap = FpsRules.UNLIMITED;

    /** Keyboard/mouse input (InactivityFpsLimiter.onInput). */
    public static void onInput() { lastInput = System.currentTimeMillis(); }

    public static long idleMs() { return Math.max(0, System.currentTimeMillis() - lastInput); }

    /** Called with the cap vanilla picked for this frame; returns ours (never higher). */
    public static int apply(int vanilla) {
        MinecraftClient mc = MinecraftClient.getInstance();
        PkConfig c = PkConfig.get();
        boolean minimized = mc.getWindow() != null && (mc.getWindow().isMinimized() || mc.getWindow().getWidth() <= 0);
        int cap = FpsRules.limit(vanilla, c.dynamicFps, mc.isWindowFocused(), minimized, idleMs(), mc.world != null,
                c.unfocusedFps, c.minimizedFps, c.afkFps, c.afkMinutes, c.afkFpsCap);
        lastCap = cap;
        return cap;
    }

    public static void tick(MinecraftClient mc) {
        PkConfig c = PkConfig.get();
        float f = FpsRules.volume(c.dynamicFps, mc.isWindowFocused(), c.unfocusedVolume);
        if (Math.abs(f - appliedVolume) < 0.001f) return;
        appliedVolume = f;
        try {
            float master = mc.options.getSoundVolume(SoundCategory.MASTER);
            mc.getSoundManager().updateSoundVolume(SoundCategory.MASTER, master * f);
        } catch (RuntimeException e) {
            gg.pk.client.PkClient.LOG.debug("Dynamic FPS volume", e);
        }
    }

    public static String status() {
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean minimized = mc.getWindow() != null && mc.getWindow().isMinimized();
        return FpsRules.describe(mc.isWindowFocused(), minimized, idleMs(), lastCap);
    }
}
