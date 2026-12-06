package gg.pk.client.emotes;

import java.util.List;

/**
 * PK's own emotes: eight short animations played on the player model (look only). Each emote is a function of
 * time that returns angles for the model parts, written here from scratch (no other client's animation data).
 * Pure Java so poses are unit-tested and the same code can be ported to other Minecraft versions; the game side
 * copies a {@link Pose} onto the model, blended with the normal walking pose at the start and the end.
 *
 * <p>Angles are radians in Minecraft's model space: arm pitch 0 hangs down, -PI/2 points forward, -PI straight up.
 */
public final class Emotes {
    private Emotes() {}

    public record Emote(String id, String name, String icon, float seconds, boolean loops) {}

    public static final List<Emote> ALL = List.of(
            new Emote("wave", "Wave", "party", 2.4f, false),
            new Emote("dance", "Dance", "star", 4.0f, true),
            new Emote("clap", "Clap", "party", 2.2f, false),
            new Emote("point", "Point", "crosshair", 1.8f, false),
            new Emote("facepalm", "Facepalm", "freelook", 2.4f, false),
            new Emote("sit", "Sit", "day", 6.0f, true),
            new Emote("shrug", "Shrug", "party", 1.6f, false),
            new Emote("salute", "Salute", "waypoints", 2.2f, false));

    public static Emote get(String id) {
        if (id == null) return null;
        for (Emote e : ALL) if (e.id().equals(id)) return e;
        return null;
    }

    /** Looping emotes play this long at most (then stop by themselves). */
    public static final float LOOP_LIMIT = 30f;
    /** Blend in and out time in seconds. */
    public static final float BLEND = 0.18f;

    /**
     * Angles for each part, or null to keep the normal pose for that part. Each array is {pitch, yaw, roll}.
     * {@code drop} lowers the whole body in model pixels (sit).
     */
    public record Pose(float[] head, float[] body, float[] rightArm, float[] leftArm, float[] rightLeg, float[] leftLeg, float drop) {}

    /** True while an emote started {@code t} seconds ago is still playing. */
    public static boolean playing(Emote e, float t) {
        if (e == null || t < 0) return false;
        return e.loops() ? t < LOOP_LIMIT : t < e.seconds();
    }

    /** 0..1 weight: eases in over {@link #BLEND}, and out at the end of one-shot emotes. */
    public static float weight(Emote e, float t) {
        if (!playing(e, t)) return 0f;
        float in = smooth(Math.min(1f, t / BLEND));
        if (e.loops()) return in;
        float out = smooth(Math.min(1f, (e.seconds() - t) / BLEND));
        return Math.min(in, out);
    }

    private static float smooth(float x) { x = Math.max(0f, Math.min(1f, x)); return x * x * (3f - 2f * x); }

    private static final float PI = (float) Math.PI;

    private static float[] a(float p, float y, float r) { return new float[]{p, y, r}; }

    private static float sin(float x) { return (float) Math.sin(x); }

    public static Pose pose(String id, float t) {
        switch (id == null ? "" : id) {
            case "wave": {
                float w = sin(t * PI * 4f) * 0.35f;
                return new Pose(a(-0.05f, 0.15f, 0f), null, a(-2.75f, 0f, 0.35f + w), null, null, null, 0f);
            }
            case "dance": {
                float b = sin(t * PI * 2f);
                float c = sin(t * PI * 2f + PI);
                return new Pose(a(0f, b * 0.25f, b * 0.12f), a(0f, b * 0.30f, 0f),
                        a(-1.9f + b * 0.9f, 0f, 0.25f), a(-1.9f + c * 0.9f, 0f, -0.25f),
                        a(b * 0.35f, 0f, 0.05f), a(c * 0.35f, 0f, -0.05f), Math.abs(b) * 0.8f);
            }
            case "clap": {
                float k = Math.abs(sin(t * PI * 3.5f));
                return new Pose(a(0.1f, 0f, 0f), null, a(-1.25f, -0.25f - k * 0.30f, 0f), a(-1.25f, 0.25f + k * 0.30f, 0f), null, null, 0f);
            }
            case "point": {
                float in = Math.min(1f, t / 0.25f);
                return new Pose(a(0f, -0.15f * in, 0f), null, a(-1.57f * in, -0.12f, 0f), null, null, null, 0f);
            }
            case "facepalm": {
                float shake = sin(t * PI * 3f) * 0.12f;
                return new Pose(a(0.45f, shake, 0f), null, a(-2.05f, -0.62f, 0.15f), null, null, null, 0f);
            }
            case "sit": {
                float breathe = sin(t * PI * 0.8f) * 0.03f;
                return new Pose(a(breathe, 0f, 0f), null, a(-0.55f, 0.1f, 0.05f), a(-0.55f, -0.1f, -0.05f),
                        a(-1.45f, 0.18f, 0f), a(-1.45f, -0.18f, 0f), 11f);
            }
            case "shrug": {
                float up = Math.min(1f, Math.min(t, 1.6f - t) / 0.35f);
                up = Math.max(0f, up);
                return new Pose(a(0f, 0f, 0.18f * up), null, a(-0.35f * up, 0.3f * up, 0.55f * up), a(-0.35f * up, -0.3f * up, -0.55f * up),
                        null, null, 0f);
            }
            case "salute": {
                return new Pose(a(-0.05f, 0f, 0f), null, a(-2.45f, -0.55f, 0.25f), null, null, null, 0f);
            }
            default:
                return null;
        }
    }

    /** Linear blend from the normal angle to the emote angle. */
    public static float mix(float normal, float emote, float w) { return normal + (emote - normal) * w; }

    /** Emote wheel: which of {@code n} slices the mouse points at (slice 0 at the top, clockwise), -1 in the centre. */
    public static int slice(double dx, double dy, int n, double deadZone) {
        if (n <= 0 || dx * dx + dy * dy < deadZone * deadZone) return -1;
        double ang = Math.atan2(dx, -dy);          // 0 = up, clockwise positive
        if (ang < 0) ang += Math.PI * 2;
        double step = Math.PI * 2 / n;
        return (int) Math.floor((ang + step / 2) / step) % n;
    }
}
