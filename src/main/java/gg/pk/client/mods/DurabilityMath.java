package gg.pk.client.mods;

/** Pure maths for the durability alert (unit-tested). */
public final class DurabilityMath {
    private DurabilityMath() {}

    /** Percentage left (0..100), or -1 for items without durability. */
    public static int percentLeft(int maxDamage, int damage) {
        if (maxDamage <= 0) return -1;
        int left = Math.max(0, maxDamage - Math.max(0, damage));
        return (int) Math.floor(left * 100.0 / maxDamage);
    }

    /**
     * True when the item has just gone from above the threshold to at or below it. An item that is already low when
     * you pick it up warns once too ({@code previous} = -2 means "not seen before").
     */
    public static boolean crossed(int previous, int now, int threshold) {
        if (now < 0) return false;
        if (now > threshold) return false;
        return previous == -2 || previous > threshold;
    }

    public static String label(String itemName, int pct) {
        return itemName + " is at " + pct + "% durability";
    }
}
