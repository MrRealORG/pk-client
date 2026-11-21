package gg.pk.client.ui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * Rounded rectangles drawn in real screen pixels (not GUI units), with soft anti-aliased corner edges.
 * Solid colours only: every pixel is the same colour, only the edge pixels fade.
 */
public final class Round {
    private Round() {}

    private static double scale() { return MinecraftClient.getInstance().getWindow().getScaleFactor(); }

    /** Filled rounded rect. Coordinates in GUI units; radius in GUI units. */
    public static void fill(DrawContext ctx, float x, float y, float w, float h, float radius, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) return;
        double s = scale();
        int px = (int) Math.round(x * s), py = (int) Math.round(y * s);
        int pw = (int) Math.round(w * s), ph = (int) Math.round(h * s);
        int r = (int) Math.min(Math.round(radius * s), Math.min(pw, ph) / 2);
        ctx.getMatrices().push();
        ctx.getMatrices().scale((float) (1 / s), (float) (1 / s), 1f);
        // middle band
        ctx.fill(px, py + r, px + pw, py + ph - r, color);
        int a = color >>> 24, rgb = color & 0xFFFFFF;
        for (int i = 0; i < r; i++) {
            // distance from the circle centre to this row's middle
            double dy = r - i - 0.5;
            double dx = Math.sqrt(Math.max(0, (double) r * r - dy * dy));
            int inset = (int) Math.ceil(r - dx);
            double frac = inset - (r - dx);            // coverage of the edge pixel
            int top = py + i, bottom = py + ph - 1 - i;
            ctx.fill(px + inset, top, px + pw - inset, top + 1, color);
            ctx.fill(px + inset, bottom, px + pw - inset, bottom + 1, color);
            if (inset > 0 && frac > 0.02) {
                int ec = ((int) (a * frac) << 24) | rgb;
                ctx.fill(px + inset - 1, top, px + inset, top + 1, ec);
                ctx.fill(px + pw - inset, top, px + pw - inset + 1, top + 1, ec);
                ctx.fill(px + inset - 1, bottom, px + inset, bottom + 1, ec);
                ctx.fill(px + pw - inset, bottom, px + pw - inset + 1, bottom + 1, ec);
            }
        }
        ctx.getMatrices().pop();
    }

    /** 1px (real pixel) rounded outline. */
    public static void outline(DrawContext ctx, float x, float y, float w, float h, float radius, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) return;
        double s = scale();
        int px = (int) Math.round(x * s), py = (int) Math.round(y * s);
        int pw = (int) Math.round(w * s), ph = (int) Math.round(h * s);
        int r = (int) Math.min(Math.round(radius * s), Math.min(pw, ph) / 2);
        ctx.getMatrices().push();
        ctx.getMatrices().scale((float) (1 / s), (float) (1 / s), 1f);
        ctx.fill(px + r, py, px + pw - r, py + 1, color);
        ctx.fill(px + r, py + ph - 1, px + pw - r, py + ph, color);
        ctx.fill(px, py + r, px + 1, py + ph - r, color);
        ctx.fill(px + pw - 1, py + r, px + pw, py + ph - r, color);
        int a = color >>> 24, rgb = color & 0xFFFFFF;
        // corner arcs: plot pixels whose centre is near radius r - 0.5
        for (int i = 0; i < r; i++) {
            for (int j = 0; j < r; j++) {
                double dx = r - j - 0.5, dy = r - i - 0.5;
                double d = Math.abs(Math.sqrt(dx * dx + dy * dy) - (r - 0.5));
                if (d >= 1) continue;
                int c = ((int) (a * (1 - d)) << 24) | rgb;
                ctx.fill(px + j, py + i, px + j + 1, py + i + 1, c);
                ctx.fill(px + pw - 1 - j, py + i, px + pw - j, py + i + 1, c);
                ctx.fill(px + j, py + ph - 1 - i, px + j + 1, py + ph - i, c);
                ctx.fill(px + pw - 1 - j, py + ph - 1 - i, px + pw - j, py + ph - i, c);
            }
        }
        ctx.getMatrices().pop();
    }
}
