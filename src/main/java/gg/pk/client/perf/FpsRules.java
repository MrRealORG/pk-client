package gg.pk.client.perf;

/**
 * Dynamic FPS rules, pure Java so they are unit-tested. The game asks once per frame how many frames it may draw;
 * we only ever lower that number (never raise it past the player's own limit), and only while the game is in the
 * background, minimised or idle. Nothing here changes how the game plays: ticks, input and networking run as usual.
 */
public final class FpsRules {
    private FpsRules() {}

    /** Sentinel the game uses for "unlimited" (the video settings slider at its end). */
    public static final int UNLIMITED = 260;

    /**
     * @param vanilla   the frame cap the game picked by itself (already includes vanilla's minimised/AFK rule)
     * @param focused   the game window has keyboard focus
     * @param minimized the window is iconified (or has no size)
     * @param idleMs    time since the last keyboard or mouse input
     * @param inWorld   a world is loaded (AFK capping only applies in a world)
     */
    public static int limit(int vanilla, boolean enabled, boolean focused, boolean minimized, long idleMs, boolean inWorld,
                            int unfocusedFps, int minimizedFps, boolean afk, int afkMinutes, int afkFps) {
        if (!enabled) return vanilla;
        int cap = vanilla <= 0 ? UNLIMITED : vanilla;
        if (minimized) return Math.min(cap, Math.max(1, minimizedFps));
        if (!focused) cap = Math.min(cap, Math.max(5, unfocusedFps));
        if (afk && inWorld && idleMs >= afkMinutes * 60_000L) cap = Math.min(cap, Math.max(5, afkFps));
        return cap;
    }

    /** The master volume multiplier while unfocused (1 = unchanged). */
    public static float volume(boolean enabled, boolean focused, int unfocusedVolumePct) {
        if (!enabled || focused) return 1f;
        return Math.max(0, Math.min(100, unfocusedVolumePct)) / 100f;
    }

    /** Short status line for the settings screen. */
    public static String describe(boolean focused, boolean minimized, long idleMs, int cap) {
        if (minimized) return "Minimised: " + cap + " FPS";
        if (!focused) return "In the background: " + cap + " FPS";
        if (idleMs >= 60_000L) return "Idle for " + (idleMs / 60_000L) + " min";
        return "Playing: full speed";
    }
}
