package gg.pk.client.mods;

/** Damage tweaks maths: how many particle emitters a hit gets for a multiplier in percent. Pure Java. */
public final class DamageTweaks {
    private DamageTweaks() {}

    /** 0% = none, 100% = one (vanilla), 250% = two or three (random part decides), capped at five. */
    public static int emitters(int percent, double random) {
        int p = Math.max(0, Math.min(500, percent));
        int whole = p / 100;
        double frac = (p % 100) / 100.0;
        return Math.min(5, whole + (random < frac ? 1 : 0));
    }

    /** Vanilla Damage Tilt option value (0..1) for a hurt-cam strength in percent. */
    public static double tilt(int percent) { return Math.max(0, Math.min(100, percent)) / 100.0; }
}
