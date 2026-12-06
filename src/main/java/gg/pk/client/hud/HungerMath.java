package gg.pk.client.hud;

/**
 * Saturation and hunger overlay maths (our own code, AppleSkin-like idea). Shank index 0 is the rightmost shank,
 * the way the vanilla food bar is drawn. States: 0 = empty, 1 = half, 2 = full. Pure Java (unit-tested).
 */
public final class HungerMath {
    private HungerMath() {}

    /** Per shank saturation outline (saturation 0..20). */
    public static int[] saturation(float saturation) {
        int[] out = new int[10];
        int s = Math.max(0, Math.min(20, (int) Math.ceil(saturation - 0.0001f)));
        for (int i = 0; i < 10; i++) {
            int v = s - i * 2;
            out[i] = v >= 2 ? 2 : v == 1 ? 1 : 0;
        }
        return out;
    }

    /** Per shank state the food bar would show after eating ({@code hunger} 0..20, {@code gain} food points). */
    public static int[] afterEating(int hunger, int gain) {
        int h = Math.max(0, Math.min(20, hunger + Math.max(0, gain)));
        int[] out = new int[10];
        for (int i = 0; i < 10; i++) {
            int v = h - i * 2;
            out[i] = v >= 2 ? 2 : v == 1 ? 1 : 0;
        }
        return out;
    }

    /** True when shank {@code i} changes from {@code hunger} to {@code hunger + gain} (only those are previewed). */
    public static boolean changes(int hunger, int gain, int i) {
        int before = Math.max(0, Math.min(2, hunger - i * 2));
        int after = Math.max(0, Math.min(2, Math.min(20, hunger + Math.max(0, gain)) - i * 2));
        return after > before;
    }

    /** Saturation after eating, capped by the new hunger level like vanilla. */
    public static float saturationAfter(int hunger, float saturation, int gain, float satGain) {
        int h = Math.min(20, hunger + Math.max(0, gain));
        return Math.min(h, saturation + Math.max(0, satGain));
    }

    /** Pulsing alpha (0.35..0.85) for the preview, from a millisecond clock. */
    public static float pulse(long ms) {
        return 0.6f + 0.25f * (float) Math.sin(ms / 220.0);
    }

    /** Durability left in percent (0..100), or -1 for items without durability. */
    public static int durabilityPercent(int maxDamage, int damage) {
        if (maxDamage <= 0) return -1;
        return Math.max(0, Math.min(100, Math.round((maxDamage - damage) * 100f / maxDamage)));
    }
}
