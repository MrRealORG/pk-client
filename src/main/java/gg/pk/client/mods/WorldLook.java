package gg.pk.client.mods;

import gg.pk.client.config.PkConfig;

/**
 * Time and weather changer: what your own sky looks like. Client-side only; the server's time and weather (mob
 * spawning, crops, beds, other players' view) are untouched. Off in ReplayMod replays so recordings show what
 * really happened.
 */
public final class WorldLook {
    private WorldLook() {}

    private static int bypass;

    /** Runs {@code r} with the real time of day visible (Day counter and similar readouts). */
    public static long realTimeOfDay(net.minecraft.world.World world) {
        bypass++;
        try { return world.getTimeOfDay(); } finally { bypass--; }
    }

    /** Fixed time of day for the client sky, or -1 for the real one. */
    public static long timeOverride() {
        PkConfig c = PkConfig.get();
        if (!c.timeChanger || bypass > 0 || gg.pk.client.compat.ReplayCompat.cameraFeaturesOff()) return -1;
        return c.timeOfDay;
    }

    /** Rain gradient override (0 or 1) or -1 for the real weather. */
    public static float rainOverride() {
        PkConfig c = PkConfig.get();
        if (!c.weatherChanger || gg.pk.client.compat.ReplayCompat.cameraFeaturesOff()) return -1f;
        return "clear".equals(c.weather) ? 0f : 1f;
    }

    public static float thunderOverride() {
        PkConfig c = PkConfig.get();
        if (!c.weatherChanger || gg.pk.client.compat.ReplayCompat.cameraFeaturesOff()) return -1f;
        return "thunder".equals(c.weather) ? 1f : 0f;
    }

    /** Label for a time in ticks (0 = 06:00). Pure, unit-tested. */
    public static String clock(int ticks) {
        int t = ((ticks % 24000) + 24000) % 24000;
        int minutes = (int) ((t / 1000.0 * 60 + 6 * 60) % (24 * 60));
        return String.format(java.util.Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
    }
}
