package gg.pk.legacy.util;

/** ARGB helpers. PK look: dark cards, indigo accent #7C83F7, no neon, no gradient text. */
public final class Colors {
    private Colors() {}

    public static final int ACCENT = 0xFF7C83F7;   // PK indigo
    public static final int BG = 0xFF0E0F13;
    public static final int PANEL = 0xFF15161C;
    public static final int CARD = 0xFF1C1D25;
    public static final int CARD_HOVER = 0xFF252733;
    public static final int LINE = 0x22FFFFFF;
    public static final int TEXT = 0xFFF2F3F7;
    public static final int MUTED = 0xFF9A9DAB;
    public static final int DIM = 0xFF6B6E7C;
    public static final int GOOD = 0xFF51CF66;
    public static final int BAD = 0xFFFF6B6B;

    /** "#RRGGBB" → 0xFFRRGGBB, or {@code fallback}. */
    public static int parse(String hex, int fallback) {
        if (hex == null) return fallback;
        String h = hex.startsWith("#") ? hex.substring(1) : hex;
        if (!h.matches("[0-9a-fA-F]{6}")) return fallback;
        return 0xFF000000 | Integer.parseInt(h, 16);
    }

    public static String hex(int argb) { return String.format("#%06X", argb & 0xFFFFFF); }

    public static int alpha(int argb, float a) {
        int al = Math.round(Math.max(0f, Math.min(1f, a)) * ((argb >>> 24) & 0xFF));
        return (al << 24) | (argb & 0xFFFFFF);
    }

    public static int withAlpha(int rgb, int alpha255) { return (Math.max(0, Math.min(255, alpha255)) << 24) | (rgb & 0xFFFFFF); }

    public static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int aa = (a >>> 24) & 0xFF, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return (Math.round(aa + (ba - aa) * t) << 24) | (Math.round(ar + (br - ar) * t) << 16)
                | (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
    }
}
