package gg.pk.client.util;

/** ARGB helpers. All colours are 0xAARRGGBB ints. */
public final class Colors {
    private Colors() {}

    /** Parses #RRGGBB or RRGGBB (also #RGB). Returns opaque ARGB, or null when invalid. */
    public static Integer parseHex(String s) {
        if (s == null) return null;
        String h = s.trim();
        if (h.startsWith("#")) h = h.substring(1);
        if (h.length() == 3) {
            h = "" + h.charAt(0) + h.charAt(0) + h.charAt(1) + h.charAt(1) + h.charAt(2) + h.charAt(2);
        }
        if (h.length() != 6) return null;
        for (int i = 0; i < 6; i++) if (Character.digit(h.charAt(i), 16) < 0) return null;
        return 0xFF000000 | Integer.parseInt(h, 16);
    }

    public static String toHex(int argb) { return String.format("#%06X", argb & 0xFFFFFF); }

    public static int withAlpha(int argb, float alpha) {
        int a = Math.round(Math.max(0f, Math.min(1f, alpha)) * ((argb >>> 24) & 0xFF));
        return (a << 24) | (argb & 0xFFFFFF);
    }

    /** Moves each channel toward white by amount (0..255). */
    public static int lighten(int argb, int amount) {
        int r = Math.min(255, ((argb >> 16) & 0xFF) + amount);
        int g = Math.min(255, ((argb >> 8) & 0xFF) + amount);
        int b = Math.min(255, (argb & 0xFF) + amount);
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    /** Linear blend of two colours, t in 0..1. Used for hover transitions, not for drawing gradients. */
    public static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int aa = (a >>> 24), ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24), br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return (Math.round(aa + (ba - aa) * t) << 24) | (Math.round(ar + (br - ar) * t) << 16)
                | (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
    }

    /** Relative luminance 0..1, for picking readable text on a coloured fill. */
    public static double luminance(int argb) {
        double r = ((argb >> 16) & 0xFF) / 255.0, g = ((argb >> 8) & 0xFF) / 255.0, b = (argb & 0xFF) / 255.0;
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    public static int readableTextOn(int fill) { return luminance(fill) > 0.6 ? 0xFF111214 : 0xFFFFFFFF; }
}
