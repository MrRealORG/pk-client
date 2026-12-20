package gg.pk.client.hud;

/** Session time for the Session HUD item (pure, unit-tested). */
public final class SessionClock {
    private SessionClock() {}

    private static long worldSince;
    private static String worldKey;

    /** Called every tick with a key for the current world/server (null = in menus). */
    public static void tick(String key, long nowMs) {
        if (key == null) { worldKey = null; worldSince = 0; return; }
        if (!key.equals(worldKey)) { worldKey = key; worldSince = nowMs; }
    }

    public static long sinceMs(long nowMs) { return worldKey == null ? -1 : Math.max(0, nowMs - worldSince); }

    /** 0:42, 12:05, 1:02:33. */
    public static String format(long ms) {
        if (ms < 0) return "-";
        long s = ms / 1000, h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
        return h > 0 ? String.format(java.util.Locale.ROOT, "%d:%02d:%02d", h, m, sec)
                : String.format(java.util.Locale.ROOT, "%d:%02d", m, sec);
    }
}
