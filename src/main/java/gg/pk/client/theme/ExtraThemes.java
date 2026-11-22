package gg.pk.client.theme;

import gg.pk.client.util.Colors;
import net.minecraft.client.gui.DrawContext;

import static gg.pk.client.theme.ThemeBackground.PARTS;
import static gg.pk.client.theme.ThemeBackground.RIDGE;
import static gg.pk.client.theme.ThemeBackground.RIDGE2;
import static gg.pk.client.theme.ThemeBackground.STARS;

/**
 * The second set of PK pixel themes: Retro Arcade, Deep Ocean, Desert Dusk, Snowfall and Halloween Night.
 * Same rules as {@link ThemeBackground}: solid pixels on a coarse grid (one art pixel = p GUI units, about
 * 110 art pixels tall), stepped colour bands instead of gradients, and all motion driven by {@code t} so
 * Reduce motion freezes it.
 */
final class ExtraThemes {
    private ExtraThemes() {}

    private static void px(DrawContext ctx, int x, int y, int w, int h, int c) {
        if (w > 0 && h > 0) ctx.fill(x, y, x + w, y + h, c);
    }

    /** A filled pixel circle, r in art pixels. */
    private static void disc(DrawContext ctx, int cx, int cy, int r, int p, int c) {
        for (int j = -r; j < r; j++) {
            double yy = j + 0.5;
            int hw = (int) Math.round(Math.sqrt(Math.max(0, r * r - yy * yy)));
            px(ctx, cx - hw * p, cy + j * p, hw * 2 * p, p, c);
        }
    }

    private static double frac(double v) { return v - Math.floor(v); }

    // ---------------------------------------------------------------- Retro Arcade

    private static final String[] INVADER_A = {
            "..1.....1..", "...1...1...", "..1111111..", ".11.111.11.", "11111111111", "1.1111111.1", "1.1.....1.1", "...11.11..."};
    private static final String[] INVADER_B = {
            "..1.....1..", "1..1...1..1", "1.1111111.1", "111.111.111", "11111111111", ".111111111.", "..1.....1..", ".1.......1."};

    static void arcade(DrawContext ctx, int x, int y, int w, int h, int p, double t) {
        px(ctx, x, y, w, h, 0xFF140F1C);
        int horizon = y + (int) (h * 0.60);
        // sparse stars
        for (int i = 0; i < STARS.length; i += 2) {
            float[] s = STARS[i];
            int sy = y + (int) (s[1] * (horizon - y - p * 4));
            float tw = (float) (0.4 + 0.6 * Math.abs(Math.sin(t * (0.5 + s[2]) + i)));
            px(ctx, x + (int) (s[0] * w), sy, p, p, Colors.withAlpha(s[2] < 0.5f ? 0xFF7CF7FF : 0xFFFFC4E8, tw));
        }
        // neon sun: three solid bands, the lower half cut by stripes that slide down
        int r = 20, cx = x + w / 2, cy = horizon - p * 2;
        for (int j = -r; j < 0; j++) {
            double yy = j + 0.5;
            int hw = (int) Math.round(Math.sqrt(r * r - yy * yy));
            int band = j < -r * 2 / 3 ? 0xFFFFD84A : (j < -r / 3 ? 0xFFFF9A3D : 0xFFFF4FB8);
            if (j > -r / 2 && frac((j + t * 2.5) / 5.0) < 0.28) continue;
            px(ctx, cx - hw * p, cy + j * p, hw * 2 * p, p, band);
        }
        // mountains on the horizon
        int step = p * 4, cols = w / step + 2;
        for (int i = 0; i < cols; i++) {
            int mh = RIDGE[(i + 4) % RIDGE.length] * p * 2;
            int dist = Math.abs(x + i * step - cx);
            if (dist < r * p * 0.9) mh = mh / 3;   // keep the sun clear
            px(ctx, x + i * step, horizon - mh, step, mh, 0xFF2A1640);
            px(ctx, x + i * step, horizon - mh, step, p, 0xFF4A2470);
        }
        // grid floor rolling towards you
        int bottom = y + h;
        px(ctx, x, horizon, w, bottom - horizon, 0xFF1A0F26);
        px(ctx, x, horizon, w, p, 0xFFFF4FB8);
        int lines = 9;
        double f = frac(t * 0.6);
        for (int k = 0; k < lines; k++) {
            double z = (k + f) / lines;
            int ly = horizon + (int) ((bottom - horizon) * z * z);
            px(ctx, x, ly, w, Math.max(1, p / 2 + (z > 0.5 ? p / 2 : 0)), z > 0.45 ? 0xFFE0439F : 0xFF8C2C6E);
        }
        int spokes = 11, spacing = Math.max(p * 6, w / 7);
        int rowStep = p * 2;
        for (int yy = horizon + p; yy < bottom; yy += rowStep) {
            double k = (yy - horizon) / (double) (bottom - horizon);
            for (int i = -spokes; i <= spokes; i++) {
                int sx = cx + (int) (i * spacing * (0.06 + 0.94 * k));
                if (sx < x - p || sx > x + w) continue;
                px(ctx, sx, yy, p, rowStep, k > 0.45 ? 0xFFE0439F : 0xFF8C2C6E);
            }
        }
        // invaders marching in step
        int a = Math.max(1, p);
        int shift = (int) Math.floor(t * 1.5) % 8;
        int march = (shift < 4 ? shift : 8 - shift) * p * 3;
        boolean frame = ((int) Math.floor(t * 1.5)) % 2 == 0;
        String[] sprite = frame ? INVADER_A : INVADER_B;
        int count = Math.max(3, Math.min(7, w / (p * 22)));
        int rowW = count * 16 * a;
        int ix0 = x + (w - rowW) / 2 - p * 6 + march, iy = y + (int) (h * 0.10);
        for (int n = 0; n < count; n++) {
            int c = n % 2 == 0 ? 0xFF7CF7FF : 0xFFFF4FB8;
            for (int rr = 0; rr < sprite.length; rr++)
                for (int cc = 0; cc < sprite[rr].length(); cc++)
                    if (sprite[rr].charAt(cc) == '1') px(ctx, ix0 + n * 16 * a + cc * a, iy + rr * a, a, a, c);
        }
        // scanlines
        int sl = Math.max(2, p * 3);
        for (int yy = y; yy < bottom; yy += sl) px(ctx, x, yy, w, 1, 0x1A000000);
    }

    // ---------------------------------------------------------------- Deep Ocean

    static void ocean(DrawContext ctx, int x, int y, int w, int h, int p, double t) {
        int[] bands = {0xFF14456B, 0xFF103A5C, 0xFF0D304D, 0xFF0A2640, 0xFF081E33};
        int bh = (int) Math.ceil(h / (double) bands.length);
        for (int i = 0; i < bands.length; i++) px(ctx, x, y + i * bh, w, Math.min(bh, y + h - (y + i * bh)), bands[i]);
        // surface shimmer
        int step = p * 4, cols = w / step + 2;
        for (int i = 0; i < cols; i++) {
            float s = (float) (0.5 + 0.5 * Math.sin(t * 1.6 + i * 0.8));
            if (s > 0.55f) px(ctx, x + i * step, y + p, step - p, p, Colors.withAlpha(0xFFBFE8FF, (s - 0.5f) * 0.9f));
        }
        // light rays, slanted and slowly swaying
        int floor = y + (int) (h * 0.86);
        for (int r = 0; r < 4; r++) {
            double baseX = x + w * (0.15 + r * 0.24) + Math.sin(t * 0.3 + r * 2) * p * 6;
            int rw = p * (5 + (r % 2) * 3);
            for (int yy = y; yy < floor; yy += p * 2) {
                int sx = (int) (baseX + (yy - y) * 0.35);
                px(ctx, sx, yy, rw, p * 2, 0x0FFFFFFF);
            }
        }
        // sand floor with ripples
        px(ctx, x, floor, w, y + h - floor, 0xFFB79F6B);
        for (int i = 0; i < cols; i++) {
            int bump = RIDGE2[(i + 6) % RIDGE2.length] * p / 2;
            px(ctx, x + i * step, floor - bump, step, bump + p, 0xFFC9B27A);
            if (i % 3 == 0) px(ctx, x + i * step + p, floor + p * 3, p * 2, p, 0xFF9C865A);
        }
        // a sunken chest
        int chx = x + (int) (w * 0.70), chy = floor - p * 6;
        px(ctx, chx, chy, p * 10, p * 7, 0xFF6B4423);
        px(ctx, chx, chy, p * 10, p * 2, 0xFF845530);
        px(ctx, chx, chy + p * 2, p * 10, p, 0xFF3E2714);
        px(ctx, chx + p * 4, chy + p * 2, p * 2, p * 2, Colors.mix(0xFFE8B83A, 0xFFFFE27A, (float) (0.5 + 0.5 * Math.sin(t * 2))));
        // kelp
        for (int k = 0; k < 8; k++) {
            int kx = x + (int) (w * (0.05 + k * 0.125)) + (k % 2) * p * 3;
            int segs = 10 + (k * 5) % 9;
            for (int s = 0; s < segs; s++) {
                int off = (int) Math.round(Math.sin(t * 1.1 + s * 0.45 + k) * s * p * 0.35);
                int sy = floor - (s + 1) * p * 3;
                px(ctx, kx + off, sy, p * 2, p * 3, s % 2 == 0 ? 0xFF2E7D4F : 0xFF378F5C);
                if (s % 3 == 1) px(ctx, kx + off + (s % 2 == 0 ? -p * 2 : p * 2), sy + p, p * 2, p, 0xFF46A86C);
            }
        }
        // fish
        int[][] fish = {{0xFFFF8A3D, 0xFFFFF0E0}, {0xFFFFD84A, 0xFF2F6FB5}, {0xFF7CF7FF, 0xFF1B6C8C}, {0xFFFF6B9A, 0xFFFFE0EA}};
        for (int n = 0; n < 4; n++) {
            double speed = 0.025 + n * 0.008;
            boolean left = n % 2 == 1;
            double pos = frac(n * 0.31 + t * speed) * 1.3 - 0.15;
            int fx = x + (int) ((left ? 1 - pos : pos) * w);
            int fy = y + (int) (h * (0.22 + n * 0.15)) + (int) (Math.sin(t * 1.4 + n) * p * 2);
            int body = fish[n][0], stripe = fish[n][1];
            int dir = left ? -1 : 1;
            px(ctx, fx - p * 3, fy - p, p * 6, p * 3, body);
            px(ctx, fx - p * 2, fy - p * 2, p * 4, p, body);
            px(ctx, fx - p * 2, fy + p * 2, p * 4, p, body);
            px(ctx, fx - (dir > 0 ? p : 0), fy - p * 2, p, p * 5, stripe);
            int tail = dir > 0 ? fx - p * 5 : fx + p * 3;
            px(ctx, tail, fy - p * 2, p * 2, p * 2, body);
            px(ctx, tail, fy + p, p * 2, p * 2, body);
            px(ctx, dir > 0 ? fx + p * 2 : fx - p * 3, fy - p, p, p, 0xFF0A1622);
        }
        // bubbles
        for (int i = 0; i < PARTS.length; i += 2) {
            float[] q = PARTS[i];
            double yy = frac(q[1] - t * 0.04 * q[2]);
            int bx = x + (int) (q[0] * w + Math.sin(t * 2 + q[3] * 10) * p * 2), by = y + (int) (yy * (floor - y));
            int s = q[3] < 0.3f ? p * 2 : p;
            px(ctx, bx, by, s, s, Colors.withAlpha(0xFFCFF0FF, 0.55f));
            if (s > p) px(ctx, bx, by, p, p, 0xCCFFFFFF);
        }
    }

    // ---------------------------------------------------------------- Desert Dusk

    static void desert(DrawContext ctx, int x, int y, int w, int h, int p, double t) {
        int horizon = y + (int) (h * 0.62);
        int[] sky = {0xFF3B2A4F, 0xFF5E3355, 0xFF8E4352, 0xFFC25A48, 0xFFE57F45, 0xFFF3A65A};
        int bh = Math.max(1, (horizon - y) / sky.length);
        for (int i = 0; i < sky.length; i++) {
            int by = y + i * bh;
            int hgt = i == sky.length - 1 ? horizon - by : bh;
            px(ctx, x, by, w, hgt, sky[i]);
            if (i > 0) {   // a checker row where two bands meet, like hand-dithered pixel art
                for (int dx = 0; dx < w; dx += p * 2) px(ctx, x + dx, by - p, p, p, sky[i]);
            }
        }
        // first stars in the dark top band
        for (int i = 0; i < 24; i++) {
            float[] s = STARS[i];
            float tw = (float) (0.3 + 0.7 * Math.abs(Math.sin(t * 0.7 + i)));
            px(ctx, x + (int) (s[0] * w), y + (int) (s[1] * bh * 1.5), p, p, Colors.withAlpha(0xFFFFE9C9, tw));
        }
        // low sun sinking into the dunes
        int sun = 15, scx = x + (int) (w * 0.62), scy = horizon - p * 3;
        for (int j = -sun; j < 0; j++) {
            double yy = j + 0.5;
            int hw = (int) Math.round(Math.sqrt(sun * sun - yy * yy));
            if (j > -sun / 2 && (j % 4 == 0)) continue;
            px(ctx, scx - hw * p, scy + j * p, hw * 2 * p, p, 0xFFFFD27A);
        }
        // a desert temple far away
        int px0 = x + (int) (w * 0.24), base = horizon + p * 2;
        for (int s = 0; s < 7; s++) px(ctx, px0 + s * p * 2, base - (s + 1) * p * 2, (14 - s * 2) * p * 2, p * 2, s % 2 == 0 ? 0xFF8C4A3E : 0xFF7E4238);
        px(ctx, px0 + p * 12, base - p * 18, p * 4, p * 4, 0xFF6A3530);
        // dunes
        int step = p * 4, cols = w / step + 2;
        for (int i = 0; i < cols; i++) {
            int dx = x + i * step;
            int far = (int) Math.round((Math.sin(i * 0.22 + 1) * 3 + Math.sin(i * 0.07) * 4 + 4) * p);
            px(ctx, dx, horizon - far, step, y + h - (horizon - far), 0xFFD98A4E);
            px(ctx, dx, horizon - far, step, p, 0xFFF0A866);
        }
        int nearY = y + (int) (h * 0.80);
        for (int i = 0; i < cols; i++) {
            int dx = x + i * step;
            int near = (int) Math.round((Math.sin(i * 0.15 + 3) * 4 + Math.sin(i * 0.41) * 2 + 4) * p);
            px(ctx, dx, nearY - near, step, y + h - (nearY - near), 0xFFB8673A);
            px(ctx, dx, nearY - near, step, p, 0xFFD58650);
        }
        // cacti
        int[] cxs = {(int) (w * 0.10), (int) (w * 0.46), (int) (w * 0.86)};
        for (int n = 0; n < cxs.length; n++) {
            int cx = x + cxs[n], ch = p * (12 + n * 3), cb = nearY + p * 2;
            int green = 0xFF4C7A3A, light = 0xFF5E9147;
            px(ctx, cx, cb - ch, p * 3, ch, green);
            px(ctx, cx, cb - ch, p, ch, light);
            px(ctx, cx - p * 3, cb - ch + p * 5, p * 3, p * 2, green);
            px(ctx, cx - p * 3, cb - ch + p * 2, p * 2, p * 4, green);
            px(ctx, cx + p * 3, cb - ch + p * 7, p * 3, p * 2, green);
            px(ctx, cx + p * 4, cb - ch + p * 4, p * 2, p * 4, green);
        }
        // wind-blown sand
        for (int i = 0; i < PARTS.length; i++) {
            float[] q = PARTS[i];
            double xx = frac(q[0] + t * 0.05 * q[2]);
            int sy = horizon + (int) (q[1] * (y + h - horizon));
            px(ctx, x + (int) (xx * w), sy, p * (q[3] < 0.3f ? 2 : 1), p, Colors.withAlpha(0xFFFFD8A0, 0.6f));
        }
    }

    // ---------------------------------------------------------------- Snowfall

    static void snow(DrawContext ctx, int x, int y, int w, int h, int p, double t) {
        int[] sky = {0xFF141B2B, 0xFF18213A, 0xFF1D2843, 0xFF22304D};
        int bh = (int) Math.ceil(h * 0.7 / sky.length);
        px(ctx, x, y, w, h, sky[sky.length - 1]);
        for (int i = 0; i < sky.length; i++) px(ctx, x, y + i * bh, w, bh, sky[i]);
        // aurora ribbons
        int step = p * 2, cols = w / step + 2;
        int[] aur = {0x2E3DFFB0, 0x2442D6FF, 0x1E9C7BFF};
        for (int r = 0; r < 3; r++) {
            for (int i = 0; i < cols; i++) {
                double wave = Math.sin(i * 0.05 + t * 0.35 + r * 1.7) * 6 + Math.sin(i * 0.13 - t * 0.2 + r) * 3;
                int ay = y + (int) (h * (0.12 + r * 0.07)) + (int) (wave * p);
                px(ctx, x + i * step, ay, step, p * (6 - r), aur[r]);
            }
        }
        // stars
        for (int i = 0; i < STARS.length; i += 3) {
            float[] s = STARS[i];
            float tw = (float) (0.35 + 0.65 * Math.abs(Math.sin(t * (0.5 + s[2]) + i)));
            px(ctx, x + (int) (s[0] * w), y + (int) (s[1] * h * 0.5), p, p, Colors.withAlpha(0xFFEAF2FF, tw));
        }
        // snowy hills
        int hstep = p * 4, hcols = w / hstep + 2;
        int far = y + (int) (h * 0.66), near = y + (int) (h * 0.80);
        for (int i = 0; i < hcols; i++) {
            int a = RIDGE[(i + 2) % RIDGE.length] * p * 3, b = RIDGE2[(i + 8) % RIDGE2.length] * p * 2;
            px(ctx, x + i * hstep, far - a, hstep, y + h - (far - a), 0xFFAFC0D4);
            px(ctx, x + i * hstep, near - b, hstep, y + h - (near - b), 0xFFE6EDF5);
            px(ctx, x + i * hstep, near - b + p * 2, hstep, p, 0xFFC9D5E3);
        }
        // pines with snow on every tier
        float[] trees = {0.06f, 0.16f, 0.30f, 0.78f, 0.90f};
        for (int n = 0; n < trees.length; n++) {
            int tx = x + (int) (w * trees[n]);
            int base = near + p * 2 - (n % 2) * p * 3;
            int tiers = 3 + (n % 2);
            int size = 5 + (n * 3) % 4;
            px(ctx, tx - p, base - p * 3, p * 2, p * 3, 0xFF3A2A20);
            for (int k = 0; k < tiers; k++) {
                int ty = base - p * 3 - (k + 1) * p * 5;
                int widest = size + (tiers - k);           // art pixels each side at the tier's base
                for (int r = 0; r < 5; r++) {
                    int half = Math.max(1, widest * (r + 1) / 5);
                    px(ctx, tx - half * p, ty + r * p, half * 2 * p, p, 0xFF1E3B30);
                }
                px(ctx, tx - widest * p, ty + p * 4, widest * 2 * p, p, 0xFFE6EDF5);
                px(ctx, tx - widest * p / 2, ty + p * 2, p * 2, p, 0xFFE6EDF5);
                px(ctx, tx - p, ty, p * 2, p, 0xFFE6EDF5);
            }
        }
        // cabin with a warm window and chimney smoke
        int cbx = x + (int) (w * 0.56), cby = near - p * 9;
        px(ctx, cbx, cby, p * 14, p * 9, 0xFF5A3A26);
        px(ctx, cbx, cby + p * 3, p * 14, p, 0xFF4A2F1F);
        px(ctx, cbx, cby + p * 6, p * 14, p, 0xFF4A2F1F);
        for (int r = 0; r < 4; r++) px(ctx, cbx - p * 2 + r * p * 2, cby - (r + 1) * p * 2, p * 18 - r * p * 4, p * 2, r == 3 ? 0xFFE6EDF5 : 0xFF3B2F2B);
        px(ctx, cbx - p * 2, cby - p * 2, p * 18, p, 0xFFE6EDF5);
        px(ctx, cbx + p * 10, cby - p * 9, p * 2, p * 5, 0xFF4A4A52);
        float glow = (float) (0.6 + 0.4 * Math.sin(t * 3.1) * Math.sin(t * 1.7));
        px(ctx, cbx + p * 3, cby + p * 3, p * 3, p * 3, Colors.mix(0xFFE89A3A, 0xFFFFE08A, glow));
        px(ctx, cbx + p * 8, cby + p * 4, p * 3, p * 5, 0xFF3A2416);
        for (int s = 0; s < 5; s++) {
            double life = frac(t * 0.25 + s / 5.0);
            int sx = cbx + p * 10 + (int) (Math.sin(life * 6 + s) * p * 2 + life * p * 6);
            int sy = cby - p * 10 - (int) (life * p * 22);
            int sz = p * (2 + (int) (life * 3));
            px(ctx, sx, sy, sz, sz, Colors.withAlpha(0xFFB8C2CF, (float) (0.5 * (1 - life))));
        }
        // snowflakes
        for (int i = 0; i < PARTS.length; i++) {
            float[] q = PARTS[i];
            double yy = frac(q[1] + t * 0.03 * q[2]);
            int fx = x + (int) (frac(q[0] + Math.sin(t * 0.7 + q[3] * 9) * 0.01) * w), fy = y + (int) (yy * h);
            int s = q[3] < 0.25f ? p * 2 : p;
            px(ctx, fx, fy, s, s, q[3] < 0.6f ? 0xFFFFFFFF : 0xCCDDE8F5);
        }
    }

    // ---------------------------------------------------------------- Halloween Night

    static void halloween(DrawContext ctx, int x, int y, int w, int h, int p, double t) {
        px(ctx, x, y, w, h, 0xFF1B1226);
        px(ctx, x, y + (int) (h * 0.35), w, (int) (h * 0.65), 0xFF221630);
        for (int i = 0; i < STARS.length; i += 3) {
            float[] s = STARS[i];
            float tw = (float) (0.3 + 0.7 * Math.abs(Math.sin(t * 0.8 + i)));
            px(ctx, x + (int) (s[0] * w), y + (int) (s[1] * h * 0.6), p, p, Colors.withAlpha(0xFFE9DDFF, tw));
        }
        // big moon with craters and a soft ring
        int mr = 16, mcx = x + (int) (w * 0.68), mcy = y + (int) (h * 0.30);
        disc(ctx, mcx, mcy, mr + 2, p, 0x14F5D98A);
        disc(ctx, mcx, mcy, mr, p, 0xFFF2D27E);
        px(ctx, mcx - p * 6, mcy - p * 5, p * 4, p * 3, 0xFFDDB966);
        px(ctx, mcx + p * 4, mcy + p * 2, p * 5, p * 4, 0xFFDDB966);
        px(ctx, mcx - p * 2, mcy + p * 8, p * 3, p * 2, 0xFFDDB966);
        // bats flapping across the sky
        for (int b = 0; b < 6; b++) {
            double pos = frac(b * 0.19 + t * (0.03 + b * 0.004));
            int bx = x + (int) (pos * (w + p * 20)) - p * 10;
            int by = y + (int) (h * (0.12 + (b % 3) * 0.1)) + (int) (Math.sin(t * 2 + b * 2) * p * 4);
            boolean up = ((int) Math.floor(t * 6 + b)) % 2 == 0;
            int c = 0xFF0B0810;
            px(ctx, bx - p, by, p * 2, p * 2, c);
            if (up) {
                px(ctx, bx - p * 4, by - p * 2, p * 3, p, c); px(ctx, bx - p * 2, by - p, p, p, c);
                px(ctx, bx + p, by - p * 2, p * 3, p, c); px(ctx, bx + p, by - p, p, p, c);
            } else {
                px(ctx, bx - p * 4, by + p, p * 3, p, c); px(ctx, bx + p, by + p, p * 3, p, c);
                px(ctx, bx - p * 5, by + p * 2, p, p, c); px(ctx, bx + p * 4, by + p * 2, p, p, c);
            }
        }
        // hills
        int step = p * 4, cols = w / step + 2;
        int ground = y + (int) (h * 0.80);
        for (int i = 0; i < cols; i++) {
            int a = RIDGE[(i + 7) % RIDGE.length] * p * 3;
            px(ctx, x + i * step, ground - p * 6 - a, step, y + h, 0xFF180F22);
        }
        for (int i = 0; i < cols; i++) {
            int b = RIDGE2[(i + 1) % RIDGE2.length] * p;
            px(ctx, x + i * step, ground - b, step, y + h - (ground - b), 0xFF100A16);
        }
        // a bare, twisted tree
        int tx = x + (int) (w * 0.13), tb = ground;
        int bark = 0xFF0A070E;
        px(ctx, tx, tb - p * 30, p * 4, p * 30, bark);
        px(ctx, tx - p * 2, tb - p * 3, p * 8, p * 3, bark);
        int[][] limbs = {{4, -26, 8, 2}, {10, -30, 2, 4}, {-8, -22, 8, 2}, {-10, -26, 2, 4}, {4, -18, 6, 2}, {9, -21, 2, 3},
                {0, -34, 2, 4}, {2, -37, 2, 3}, {-4, -31, 4, 2}};
        for (int[] l : limbs) px(ctx, tx + l[0] * p, tb + l[1] * p, l[2] * p, l[3] * p, bark);
        // gravestones
        int[] gx = {(int) (w * 0.36), (int) (w * 0.44), (int) (w * 0.90)};
        for (int n = 0; n < gx.length; n++) {
            int sx = x + gx[n], sh = p * (8 + n % 2 * 2);
            px(ctx, sx, ground - sh, p * 6, sh, 0xFF4A4458);
            px(ctx, sx + p, ground - sh - p, p * 4, p, 0xFF4A4458);
            px(ctx, sx + p * 2, ground - sh + p * 2, p * 2, p * 4, 0xFF3A3546);
            px(ctx, sx + p, ground - sh + p * 3, p * 4, p, 0xFF3A3546);
        }
        // pumpkins with flickering faces
        int[] pxs = {(int) (w * 0.26), (int) (w * 0.55), (int) (w * 0.76)};
        for (int n = 0; n < pxs.length; n++) {
            int s = n == 1 ? 2 : 1;
            int pw = s == 2 ? p * 14 : p * 10, ph = s == 2 ? p * 10 : p * 7;
            int pxx = x + pxs[n], pyy = ground + p * 2 - ph;
            px(ctx, pxx + p, pyy, pw - p * 2, ph, 0xFFE8661A);
            px(ctx, pxx, pyy + p, pw, ph - p * 2, 0xFFE8661A);
            px(ctx, pxx + pw / 2 - p, pyy, p, ph, 0xFFC4520F);
            px(ctx, pxx + pw / 4, pyy + p, p, ph - p * 2, 0xFFF0802E);
            px(ctx, pxx + pw / 2 - p, pyy - p * 2, p * 2, p * 2, 0xFF3F6B2A);
            float f = (float) (0.55 + 0.45 * Math.abs(Math.sin(t * 5 + n * 2) * Math.sin(t * 2.3 + n)));
            int glow = Colors.mix(0xFFB84A0A, 0xFFFFE27A, f);
            int e = Math.max(p, pw / 7);
            px(ctx, pxx + pw / 4 - e / 2, pyy + ph / 3, e, e, glow);
            px(ctx, pxx + pw * 3 / 4 - e / 2, pyy + ph / 3, e, e, glow);
            px(ctx, pxx + pw / 4, pyy + ph * 2 / 3, pw / 2, p, glow);
            px(ctx, pxx + pw / 4 + p, pyy + ph * 2 / 3 - p, p, p, glow);
            px(ctx, pxx + pw * 3 / 4 - p * 2, pyy + ph * 2 / 3 - p, p, p, glow);
        }
        // low fog drifting by
        for (int i = 0; i < 6; i++) {
            double fx = frac(i * 0.21 + t * 0.012 * (1 + i % 3));
            int fw = (int) (w * 0.28);
            px(ctx, x + (int) (fx * (w + fw)) - fw, ground - p * (2 + i % 3 * 2), fw, p * 3, 0x128A7AA0);
        }
    }
}
