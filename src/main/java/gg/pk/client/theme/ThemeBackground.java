package gg.pk.client.theme;

import gg.pk.client.config.PkConfig;
import gg.pk.client.util.Colors;
import net.minecraft.client.gui.DrawContext;

import java.util.Random;

/**
 * Animated pixel-art backgrounds for PK menus, in the style of PK Launcher's themes. Everything is drawn with solid
 * pixels on a coarse grid (no gradients, no textures), so a scene costs a few hundred fills per frame and scales to
 * any size, including the small previews in the theme picker. Reduce motion freezes them.
 */
public final class ThemeBackground {
    public enum Theme {
        PK_RED("pk-red", "PK Red", "The PK band, pixel drips and sparks", 0xFFF2333F, 0xFF141518, "Classic"),
        END_VOID("end-void", "End Void", "Crystals pulse above a floating island", 0xFFB28CFF, 0xFF15121C, "Dimensions"),
        NETHER_EMBER("nether-ember", "Nether Ember", "Lava glow and rising embers", 0xFFFF5A2A, 0xFF1A1312, "Dimensions"),
        NIGHT_SKY("night-sky", "Night Sky", "Stars, a pixel moon, quiet hills", 0xFF6F8CFF, 0xFF11141D, "Calm"),
        SAKURA("sakura", "Sakura", "Blossom petals drifting at dusk", 0xFFF29BB6, 0xFF1C1519, "Calm"),
        RETRO_ARCADE("retro-arcade", "Retro Arcade", "A neon sun, a rolling grid and pixel invaders", 0xFFFF4FB8, 0xFF140F1C, "Fun"),
        DEEP_OCEAN("deep-ocean", "Deep Ocean", "Light rays, swaying kelp and passing fish", 0xFF2FA8FF, 0xFF0E151C, "Calm"),
        DESERT_DUSK("desert-dusk", "Desert Dusk", "A low sun over dunes and a desert temple", 0xFFFF8A3D, 0xFF1C1612, "Calm"),
        SNOWFALL("snowfall", "Snowfall", "Snowy pines and a warm cabin window", 0xFF7FC8FF, 0xFF121519, "Seasonal"),
        HALLOWEEN("halloween", "Halloween", "Bats, a big moon and glowing pumpkins", 0xFFFF7A1A, 0xFF16121A, "Seasonal"),
        WORLD("world", "Minecraft World", "The slowly turning game world", 0xFFF2333F, 0xFF141518, "Classic");

        public final String id, title, about, group;
        /** The menu accent and background this theme uses when "Menu colours follow the theme" is on. */
        public final int accent, background;

        Theme(String id, String title, String about, int accent, int background, String group) {
            this.id = id; this.title = title; this.about = about; this.accent = accent; this.background = background; this.group = group;
        }

        public static Theme byId(String id) {
            for (Theme t : values()) if (t.id.equals(id)) return t;
            return PK_RED;
        }
    }

    static final float[][] STARS = new float[90][3];
    static final float[][] PARTS = new float[48][4];
    static final int[] RIDGE = new int[64];
    static final int[] RIDGE2 = new int[64];

    static {
        Random r = new Random(1337);
        for (float[] s : STARS) { s[0] = r.nextFloat(); s[1] = r.nextFloat(); s[2] = r.nextFloat(); }
        for (float[] p : PARTS) { p[0] = r.nextFloat(); p[1] = r.nextFloat(); p[2] = 0.5f + r.nextFloat(); p[3] = r.nextFloat(); }
        for (int i = 0; i < RIDGE.length; i++) {
            RIDGE[i] = (int) Math.round(2 + 1.6 * Math.sin(i * 0.5) + 1.2 * Math.sin(i * 1.3 + 2) + (r.nextFloat() < 0.2 ? 1 : 0));
            RIDGE2[i] = (int) Math.round(2 + 1.4 * Math.sin(i * 0.37 + 1) + 1.1 * Math.sin(i * 0.9 + 4));
        }
    }

    private ThemeBackground() {}

    public static Theme current() { return Theme.byId(PkConfig.get().menuTheme); }

    /** Seconds of animation; frozen with Reduce motion. */
    public static double time() {
        return PkConfig.get().reduceMotion ? 12.0 : (System.currentTimeMillis() % 3_600_000L) / 1000.0;
    }

    /** Draws a theme into a rectangle (GUI units). WORLD draws nothing: the caller shows the panorama. */
    public static void render(DrawContext ctx, Theme t, int x, int y, int w, int h, double time) {
        int p = Math.max(1, Math.round(h / 110f));   // one art pixel
        switch (t) {
            case PK_RED -> pkRed(ctx, x, y, w, h, p, time);
            case END_VOID -> endVoid(ctx, x, y, w, h, p, time);
            case NETHER_EMBER -> nether(ctx, x, y, w, h, p, time);
            case NIGHT_SKY -> nightSky(ctx, x, y, w, h, p, time);
            case SAKURA -> sakura(ctx, x, y, w, h, p, time);
            case RETRO_ARCADE -> ExtraThemes.arcade(ctx, x, y, w, h, p, time);
            case DEEP_OCEAN -> ExtraThemes.ocean(ctx, x, y, w, h, p, time);
            case DESERT_DUSK -> ExtraThemes.desert(ctx, x, y, w, h, p, time);
            case SNOWFALL -> ExtraThemes.snow(ctx, x, y, w, h, p, time);
            case HALLOWEEN -> ExtraThemes.halloween(ctx, x, y, w, h, p, time);
            case WORLD -> ctx.fill(x, y, x + w, y + h, 0xFF141518);
        }
    }

    private static void px(DrawContext ctx, int x, int y, int w, int h, int c) { ctx.fill(x, y, x + w, y + h, c); }

    // ---------------------------------------------------------------- PK Red

    private static void pkRed(DrawContext ctx, int x, int y, int w, int h, int p, double t) {
        int red = PkTheme.baseAccent();
        px(ctx, x, y, w, h, 0xFF141518);
        int top = y + (int) (h * 0.30), bottom = y + (int) (h * 0.70);
        px(ctx, x, top, w, bottom - top, red);
        int step = p * 4;
        int hi = Colors.lighten(red, 40), dark = Colors.mix(red, 0xFF000000, 0.25f);
        int cols = w / step + 2;
        for (int i = 0; i < cols; i++) {
            int cx = x + i * step;
            int up = RIDGE[i % RIDGE.length] * p * 2;
            int down = RIDGE2[(i * 3 + 7) % RIDGE2.length] * p * 2;
            // top edge: stepped bumps with a light top row
            px(ctx, cx, top - up, step, up, red);
            px(ctx, cx, top - up, step, p, hi);
            if ((i * 7) % 5 == 0) px(ctx, cx + p, top - up + 2 * p, p, p, dark);
            // bottom edge: drips into the dark
            px(ctx, cx, bottom, step, down, red);
            px(ctx, cx, bottom + down - p, step, p, dark);
            if ((i * 11) % 13 == 0) px(ctx, cx + p, bottom + down + p * 2, p, p * 2, red);
        }
        // big faint PK in the dark corner
        int s = Math.max(1, h / 60);
        letterPK(ctx, x + w / 22, y + h - s * 12 - h / 20, s, 0xFF1C1E22);
        // sparks drifting up through the band
        for (float[] q : PARTS) {
            double yy = (q[1] - t * 0.03 * q[2]) % 1.0;
            if (yy < 0) yy += 1;
            int sx = x + (int) (q[0] * w), sy = y + (int) (yy * h);
            boolean inBand = sy > top && sy < bottom;
            int c = inBand ? Colors.withAlpha(0xFFFFFFFF, 0.55f) : Colors.withAlpha(hi, 0.7f);
            if (q[3] < 0.5f) px(ctx, sx, sy, p, p, c);
        }
    }

    /** "PK" in chunky 5x7 blocks. */
    private static void letterPK(DrawContext ctx, int x, int y, int s, int c) {
        String[] P = {"1111.", "1...1", "1...1", "1111.", "1....", "1....", "1...."};
        String[] K = {"1...1", "1..1.", "1.1..", "11...", "1.1..", "1..1.", "1...1"};
        int b = s * 2;
        for (int r = 0; r < 7; r++)
            for (int cc = 0; cc < 5; cc++) {
                if (P[r].charAt(cc) == '1') px(ctx, x + cc * b, y + r * b, b, b, c);
                if (K[r].charAt(cc) == '1') px(ctx, x + (cc + 7) * b, y + r * b, b, b, c);
            }
    }

    // ---------------------------------------------------------------- End Void

    private static void endVoid(DrawContext ctx, int x, int y, int w, int h, int p, double t) {
        px(ctx, x, y, w, h, 0xFF0D0A14);
        stars(ctx, x, y, w, (int) (h * 0.9), p, t, 0xFFE9DDFF, 0xFFB28CFF);
        // floating island, bobbing
        int bob = (int) Math.round(Math.sin(t * 0.8) * p * 2);
        int iw = Math.max(40, (int) (w * 0.36)) / (p * 2) * (p * 2);
        int ix = x + (w - iw) / 2, iy = y + (int) (h * 0.58) + bob;
        int endstone = 0xFFDCD8A8, endShade = 0xFFB9B482, under = 0xFF5B4E6E;
        px(ctx, ix, iy, iw, p * 3, endstone);
        px(ctx, ix, iy + p * 3, iw, p, endShade);
        int layers = Math.max(3, iw / (p * 8));
        for (int i = 0; i < layers; i++) {
            int inset = (i + 1) * iw / (2 * layers + 2) / p * p;
            px(ctx, ix + inset, iy + p * 4 + i * p * 2, iw - 2 * inset, p * 2, i % 2 == 0 ? under : Colors.lighten(under, 12));
        }
        // obsidian pillars with pulsing crystals
        int n = 4;
        for (int i = 0; i < n; i++) {
            int colX = ix + iw * (i + 1) / (n + 1) - p * 2;
            int ph = p * (10 + (i * 7) % 9);
            px(ctx, colX, iy - ph, p * 4, ph, 0xFF1B1226);
            px(ctx, colX, iy - ph, p, ph, 0xFF2A1D3A);
            float pulse = (float) (0.5 + 0.5 * Math.sin(t * 2.2 + i * 1.7));
            int crystal = Colors.mix(0xFFB28CFF, 0xFFF1E6FF, pulse);
            px(ctx, colX + p, iy - ph - p * 3, p * 2, p * 2, crystal);
            px(ctx, colX, iy - ph - p * 2, p * 4, p, Colors.withAlpha(crystal, 0.5f));
            // beam
            if (pulse > 0.75f) px(ctx, colX + p + p / 2, y, Math.max(1, p / 2), iy - ph - p * 3 - y, Colors.withAlpha(0xFFB28CFF, 0.10f));
        }
        // a tiny end city box glowing on the right of the island
        px(ctx, ix + iw - p * 10, iy - p * 5, p * 6, p * 5, 0xFF3A2C4C);
        px(ctx, ix + iw - p * 7, iy - p * 3, p * 2, p * 2, Colors.mix(0xFF9B6CFF, 0xFFE2D2FF, (float) (0.5 + 0.5 * Math.sin(t * 1.3))));
    }

    // ---------------------------------------------------------------- Nether Ember

    private static void nether(DrawContext ctx, int x, int y, int w, int h, int p, double t) {
        px(ctx, x, y, w, h, 0xFF1A0B0A);
        int step = p * 4, cols = w / step + 2;
        int far = y + (int) (h * 0.55), near = y + (int) (h * 0.72), lava = y + (int) (h * 0.86);
        for (int i = 0; i < cols; i++) {
            int cx = x + i * step;
            int a = RIDGE[(i + 9) % RIDGE.length] * p * 4, b = RIDGE2[(i * 2) % RIDGE2.length] * p * 3;
            px(ctx, cx, far - a, step, y + h - (far - a), 0xFF2E1312);
            px(ctx, cx, near - b, step, y + h - (near - b), 0xFF4A1A18);
            px(ctx, cx, near - b, step, p, 0xFF6B2420);
        }
        // lava lake with flicker
        px(ctx, x, lava, w, y + h - lava, 0xFFE0561F);
        for (int i = 0; i < cols; i++) {
            float f = (float) (0.5 + 0.5 * Math.sin(t * 3 + i * 0.9));
            px(ctx, x + i * step, lava, step, p, Colors.mix(0xFFF0712C, 0xFFFFC24A, f));
            if ((i + (int) (t * 2)) % 6 == 0) px(ctx, x + i * step + p, lava + p * 3, p * 2, p, 0xFFFFD27A);
        }
        // embers
        for (float[] q : PARTS) {
            double yy = (q[1] - t * 0.05 * q[2]) % 1.0;
            if (yy < 0) yy += 1;
            int ex = x + (int) (q[0] * w + Math.sin(t + q[3] * 9) * p * 3), ey = y + (int) (yy * h);
            float life = (float) Math.min(1.0, (1 - yy) * 3);
            px(ctx, ex, ey, p, p, Colors.withAlpha(q[3] < 0.5f ? 0xFFFFB347 : 0xFFF0712C, 0.9f * life));
        }
    }

    // ---------------------------------------------------------------- Night Sky

    private static void nightSky(DrawContext ctx, int x, int y, int w, int h, int p, double t) {
        px(ctx, x, y, w, h, 0xFF0B1020);
        stars(ctx, x, y, w, (int) (h * 0.7), p, t, 0xFFF3F1EE, 0xFF9FB4FF);
        // moon
        int m = p * 10, mx = x + (int) (w * 0.74), my = y + (int) (h * 0.16);
        px(ctx, mx, my, m, m, 0xFFF3EFD8);
        px(ctx, mx + p * 2, my + p * 3, p * 2, p * 2, 0xFFD8D2B4);
        px(ctx, mx + p * 6, my + p * 6, p * 2, p, 0xFFD8D2B4);
        px(ctx, mx - p, my - p, m + 2 * p, p, Colors.withAlpha(0xFFF3EFD8, 0.15f));
        int step = p * 4, cols = w / step + 2;
        int far = y + (int) (h * 0.70), near = y + (int) (h * 0.82);
        for (int i = 0; i < cols; i++) {
            int cx = x + i * step;
            int a = RIDGE[(i + 3) % RIDGE.length] * p * 3, b = RIDGE2[(i + 11) % RIDGE2.length] * p * 2;
            px(ctx, cx, far - a, step, y + h - (far - a), 0xFF141B33);
            px(ctx, cx, near - b, step, y + h - (near - b), 0xFF0F2A1E);
            px(ctx, cx, near - b, step, p, 0xFF1F4A30);
        }
        // a lit window on a tiny house
        int hx = x + (int) (w * 0.2), hy = near - RIDGE2[(int) ((w * 0.2) / step + 11) % RIDGE2.length] * p * 2 - p * 6;
        px(ctx, hx, hy, p * 8, p * 6, 0xFF2A1F1A);
        px(ctx, hx - p, hy - p * 2, p * 10, p * 2, 0xFF3A2A22);
        px(ctx, hx + p * 3, hy + p * 2, p * 2, p * 2, Colors.mix(0xFFFFC24A, 0xFFFFE6A0, (float) (0.5 + 0.5 * Math.sin(t * 0.7))));
    }

    // ---------------------------------------------------------------- Sakura

    private static void sakura(DrawContext ctx, int x, int y, int w, int h, int p, double t) {
        px(ctx, x, y, w, h, 0xFF2A1A26);
        px(ctx, x, y + (int) (h * 0.45), w, (int) (h * 0.55), 0xFF331F2E);
        int sun = p * 14, sx = x + (int) (w * 0.66), sy = y + (int) (h * 0.30);
        px(ctx, sx, sy, sun, sun, 0xFFF6A6B8);
        px(ctx, sx, sy + sun / 2, sun, p, 0xFF331F2E);
        px(ctx, sx, sy + sun / 2 + p * 3, sun, p, 0xFF331F2E);
        int step = p * 4, cols = w / step + 2;
        int far = y + (int) (h * 0.62), near = y + (int) (h * 0.78);
        for (int i = 0; i < cols; i++) {
            int cx = x + i * step;
            int a = RIDGE[(i + 5) % RIDGE.length] * p * 3, b = RIDGE2[(i + 2) % RIDGE2.length] * p * 2;
            px(ctx, cx, far - a, step, y + h - (far - a), 0xFF4A2A3E);
            px(ctx, cx, near - b, step, y + h - (near - b), 0xFF241622);
        }
        // a blossom tree
        int tx = x + (int) (w * 0.18), ty = near - p * 4;
        px(ctx, tx, ty - p * 16, p * 3, p * 16, 0xFF3B2418);
        int[][] blobs = {{-8, -24, 10, 7}, {0, -28, 12, 8}, {6, -22, 10, 7}, {-4, -19, 14, 5}};
        for (int[] b : blobs) px(ctx, tx + b[0] * p, ty + b[1] * p, b[2] * p, b[3] * p, 0xFFF29BB6);
        px(ctx, tx - p * 2, ty - p * 26, p * 4, p * 2, 0xFFFFC7D6);
        // petals
        for (float[] q : PARTS) {
            double yy = (q[1] + t * 0.035 * q[2]) % 1.0;
            int ex = x + (int) ((q[0] + Math.sin(t * 0.6 + q[3] * 8) * 0.03 + t * 0.01) % 1.0 * w), ey = y + (int) (yy * h);
            px(ctx, ex, ey, p * (q[3] < 0.3f ? 2 : 1), p, q[3] < 0.5f ? 0xFFFFC7D6 : 0xFFF29BB6);
        }
    }

    // ---------------------------------------------------------------- shared

    static void stars(DrawContext ctx, int x, int y, int w, int h, int p, double t, int c1, int c2) {
        for (float[] s : STARS) {
            float tw = (float) (0.35 + 0.65 * Math.abs(Math.sin(t * (0.6 + s[2]) + s[2] * 20)));
            int c = Colors.withAlpha(s[2] < 0.7f ? c1 : c2, tw);
            int sx = x + (int) (s[0] * w), sy = y + (int) (s[1] * h);
            px(ctx, sx, sy, p, p, c);
            if (s[2] > 0.93f) {   // a few bright plus-shaped stars
                px(ctx, sx - p, sy, p * 3, p, Colors.withAlpha(c, tw * 0.5f));
                px(ctx, sx, sy - p, p, p * 3, Colors.withAlpha(c, tw * 0.5f));
            }
        }
    }
}
