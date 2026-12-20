package gg.pk.legacy.r3;

import java.util.Locale;

/**
 * Client r3 rules for 1.8.9, Java 8 twins of the 1.21 client's pure classes (perf/FpsRules, mods/DurabilityMath,
 * net/ReconnectPlan, hud/SessionClock). Same numbers and wording on both versions.
 */
public final class R3Rules {
    private R3Rules() {}

    public static final int UNLIMITED = 260;

    /** Dynamic FPS: only ever lowers the cap (background, minimised). */
    public static int limit(int vanilla, boolean enabled, boolean focused, boolean minimized, int unfocusedFps, int minimizedFps) {
        if (!enabled) return vanilla;
        int cap = vanilla <= 0 ? UNLIMITED : vanilla;
        if (minimized) return Math.min(cap, Math.max(1, minimizedFps));
        if (!focused) cap = Math.min(cap, Math.max(5, unfocusedFps));
        return cap;
    }

    /** Percentage left (0..100), or -1 for items without durability. */
    public static int percentLeft(int maxDamage, int damage) {
        if (maxDamage <= 0) return -1;
        int left = Math.max(0, maxDamage - Math.max(0, damage));
        return (int) Math.floor(left * 100.0 / maxDamage);
    }

    /** True when the item just reached the threshold (previous -2 = not seen before). */
    public static boolean crossed(int previous, int now, int threshold) {
        if (now < 0 || now > threshold) return false;
        return previous == -2 || previous > threshold;
    }

    /** "0:42", "12:05", "1:02:33". */
    public static String formatSession(long ms) {
        if (ms < 0) return "-";
        long s = ms / 1000, h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
        return h > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", h, m, sec) : String.format(Locale.ROOT, "%d:%02d", m, sec);
    }

    private static long since;
    private static String key;

    public static void sessionTick(String k, long now) {
        if (k == null) { key = null; since = 0; return; }
        if (!k.equals(key)) { key = k; since = now; }
    }

    public static long sessionMs(long now) { return key == null ? -1 : Math.max(0, now - since); }
}
