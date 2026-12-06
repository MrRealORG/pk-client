package gg.pk.legacy.mods;

/** Facing from a yaw (pure). Minecraft yaw: 0 = south (+Z), 90 = west (-X), 180 = north (-Z), 270 = east (+X). */
public final class Compass {
    private Compass() {}

    public static float wrap(float yaw) { float y = yaw % 360f; return y < 0 ? y + 360f : y; }

    public static String cardinal(float yaw) {
        String[] n = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        return n[Math.round(wrap(yaw) / 45f) & 7];
    }

    public static String axis(float yaw) {
        String[] a = {"+Z", "-X", "-Z", "+X"};
        return a[Math.round(wrap(yaw) / 90f) & 3];
    }
}
