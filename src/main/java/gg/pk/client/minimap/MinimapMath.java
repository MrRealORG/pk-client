package gg.pk.client.minimap;

/** Mini-map maths: colour shading by height and screen placement. Pure Java (unit-tested). */
public final class MinimapMath {
    private MinimapMath() {}

    /** Darkens (lower than the block to the north) or lightens (higher) an RGB colour, like a paper map. */
    public static int shade(int rgb, int heightDiff) {
        float f = heightDiff > 0 ? 1.12f : heightDiff < 0 ? 0.82f : 1f;
        int r = Math.min(255, Math.round(((rgb >> 16) & 0xFF) * f));
        int g = Math.min(255, Math.round(((rgb >> 8) & 0xFF) * f));
        int b = Math.min(255, Math.round((rgb & 0xFF) * f));
        return (r << 16) | (g << 8) | b;
    }

    /** Water gets darker with depth (1..10+ blocks). */
    public static int waterDepth(int rgb, int depth) {
        float f = Math.max(0.55f, 1f - Math.min(10, Math.max(0, depth)) * 0.045f);
        int r = Math.round(((rgb >> 16) & 0xFF) * f), g = Math.round(((rgb >> 8) & 0xFF) * f), b = Math.round((rgb & 0xFF) * f);
        return (r << 16) | (g << 8) | b;
    }

    /** ABGR (NativeImage) from RGB with full alpha. */
    public static int abgr(int rgb) {
        return 0xFF000000 | ((rgb & 0xFF) << 16) | (rgb & 0xFF00) | ((rgb >> 16) & 0xFF);
    }

    /** Which rows to refresh this tick so the whole map is redrawn every {@code ticks} ticks. */
    public static int[] rowsForTick(long tick, int rows, int ticks) {
        int per = Math.max(1, (rows + ticks - 1) / ticks);
        int start = (int) ((tick % ticks) * per);
        if (start >= rows) return new int[]{0, 0};
        return new int[]{start, Math.min(rows, start + per)};
    }
}
