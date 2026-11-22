package gg.pk.client.hud;

/**
 * Combo and reach readouts. Display only: PK never changes how far you can hit or how often you click.
 * A combo is hits you land in a row; it ends when you get hit or after {@link #TIMEOUT_MS} without a hit.
 * Reach is the real distance from your eyes to the closest point of what you hit, measured the moment you hit it.
 */
public final class Combat {
    public static final long TIMEOUT_MS = 3000;
    private static int combo;
    private static long lastHit = Long.MIN_VALUE / 2;
    private static double lastReach = -1;
    private static long reachAt = Long.MIN_VALUE / 2;
    private static int lastHurtTime;

    private Combat() {}

    /** You landed a hit at {@code now}, {@code reach} blocks away (negative when unknown). */
    public static synchronized void onHit(long now, double reach) {
        if (now - lastHit > TIMEOUT_MS) combo = 0;
        combo++;
        lastHit = now;
        if (reach >= 0) { lastReach = reach; reachAt = now; }
    }

    /** You took a hit: the combo is over. */
    public static synchronized void onHurt() { combo = 0; }

    public static synchronized int combo(long now) { return now - lastHit > TIMEOUT_MS ? 0 : combo; }

    /** Distance of the last hit, or -1 when you haven't hit anything in the last 10 seconds. */
    public static synchronized double reach(long now) { return now - reachAt > 10_000 ? -1 : lastReach; }

    /** Called each tick with the player's hurt timer; a new hurt animation means you were hit. */
    public static synchronized void tickHurt(int hurtTime) {
        if (hurtTime > lastHurtTime) combo = 0;
        lastHurtTime = hurtTime;
    }

    public static synchronized void clear() {
        combo = 0;
        lastHit = Long.MIN_VALUE / 2;
        lastReach = -1;
        reachAt = Long.MIN_VALUE / 2;
        lastHurtTime = 0;
    }

    /** Heading in degrees from Minecraft yaw: 0 = north, 90 = east, 180 = south, 270 = west. */
    public static float heading(float yaw) {
        float h = (yaw + 180f) % 360f;
        return h < 0 ? h + 360f : h;
    }

    /** The 8-point name for a heading (N, NE, E ...). */
    public static String point(float heading) {
        String[] p = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        return p[Math.round(heading / 45f) & 7];
    }
}
