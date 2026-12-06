package gg.pk.client.mods;

import gg.pk.client.config.PkConfig;
import gg.pk.client.util.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

import java.util.ArrayList;
import java.util.List;

/**
 * PK crosshair: a few hand-made shapes drawn in real screen pixels (crisp at every GUI scale), with an outline,
 * a centre dot and a different colour while you aim at a mob or player. It only replaces how the crosshair looks;
 * vanilla still decides when it shows (first person, not in menus, F3 axes, attack indicator stay vanilla).
 */
public final class Crosshair {
    public enum Style {
        CROSS("cross", "Cross"), T("t", "T shape"), DOT("dot", "Dot"), CIRCLE("circle", "Circle"),
        SQUARE("square", "Square"), X("x", "X"), CHEVRON("chevron", "Arrow");
        public final String id, label;
        Style(String id, String label) { this.id = id; this.label = label; }
        public static Style byId(String id) {
            for (Style s : values()) if (s.id.equals(id)) return s;
            return CROSS;
        }
    }

    public static final int[] SWATCHES = {0xFFFFFFFF, 0xFFF2333F, 0xFFFFD84A, 0xFF4AE08A, 0xFF4FC3FF, 0xFFB28CFF, 0xFFFF4FB8, 0xFF141518};

    private Crosshair() {}

    public static boolean isStyle(String id) {
        for (Style s : Style.values()) if (s.id.equals(id)) return true;
        return false;
    }

    /** One filled rectangle in crosshair pixels, relative to the centre. */
    public record Box(int x, int y, int w, int h) {}

    /** The rectangles that make the current shape, centred on (0, 0). Pure function, unit tested. */
    public static List<Box> shape(Style style, int size, int gap, int t, boolean dot) {
        List<Box> b = new ArrayList<>();
        int lo = -(t / 2), hi = t - t / 2;          // the centre block is [lo, hi)
        switch (style) {
            case CROSS, T -> {
                b.add(new Box(hi + gap, lo, size, t));            // right
                b.add(new Box(lo - gap - size, lo, size, t));     // left
                b.add(new Box(lo, hi + gap, t, size));            // down
                if (style == Style.CROSS) b.add(new Box(lo, lo - gap - size, t, size)); // up
            }
            case DOT -> {
                int s = Math.max(2, t + size / 3);
                int o = -(s / 2);
                if (s >= 4) {   // trim the corners so a big dot reads round
                    b.add(new Box(o + 1, o, s - 2, s));
                    b.add(new Box(o, o + 1, 1, s - 2));
                    b.add(new Box(o + s - 1, o + 1, 1, s - 2));
                } else b.add(new Box(o, o, s, s));
            }
            case CIRCLE -> {
                double r = gap + size / 2.0 + 2;
                int ri = (int) Math.ceil(r);
                for (int y = -ri; y < ri; y++) {
                    int runStart = Integer.MIN_VALUE;
                    for (int x = -ri; x <= ri; x++) {
                        double d = Math.hypot(x + 0.5, y + 0.5);
                        boolean in = x < ri && d <= r && d > r - t;
                        if (in && runStart == Integer.MIN_VALUE) runStart = x;
                        if (!in && runStart != Integer.MIN_VALUE) { b.add(new Box(runStart, y, x - runStart, 1)); runStart = Integer.MIN_VALUE; }
                    }
                }
            }
            case SQUARE -> {
                int half = gap + size / 2 + 1;
                int s = half * 2 + t;
                int o = -half - t / 2;
                b.add(new Box(o, o, s, t));
                b.add(new Box(o, o + s - t, s, t));
                b.add(new Box(o, o + t, t, s - 2 * t));
                b.add(new Box(o + s - t, o + t, t, s - 2 * t));
            }
            case X -> {
                for (int i = 0; i < size; i++) {
                    int d = gap + i + 1;
                    b.add(new Box(d + lo, d + lo, t, t));
                    b.add(new Box(-d - hi, d + lo, t, t));
                    b.add(new Box(d + lo, -d - hi, t, t));
                    b.add(new Box(-d - hi, -d - hi, t, t));
                }
            }
            case CHEVRON -> {
                for (int i = 0; i < size; i++) {
                    int d = gap + i + 1;
                    b.add(new Box(d + lo, d + lo, t, t));
                    b.add(new Box(-d - hi, d + lo, t, t));
                }
            }
        }
        if (dot && style != Style.DOT) b.add(new Box(lo, lo, t, t));
        return b;
    }

    // last shape, reused while nothing changed (the crosshair draws every frame)
    private static List<Box> cached;
    private static int cachedKey = Integer.MIN_VALUE;

    static List<Box> shapeCached(Style style, int size, int gap, int t, boolean dot) {
        int key = (((style.ordinal() * 31 + size) * 31 + gap) * 31 + t) * 2 + (dot ? 1 : 0);
        if (cached == null || key != cachedKey) { cached = shape(style, size, gap, t, dot); cachedKey = key; }
        return cached;
    }

    /** Dynamic crosshair: extra gap while moving (by speed) and for a moment after an attack. Pure, unit tested. */
    public static int spread(boolean enabled, double blocksPerSecond, float attackCooldown) {
        if (!enabled) return 0;
        int move = (int) Math.min(4, Math.round(blocksPerSecond / 1.6));
        int hit = attackCooldown < 0.9f ? Math.round((1f - attackCooldown) * 3) : 0;
        return Math.min(6, move + hit);
    }

    private static int dynamicSpread() {
        PkConfig c = PkConfig.get();
        if (!c.crosshairDynamic) return 0;
        MinecraftClient mc = MinecraftClient.getInstance();
        float cd = mc.player == null ? 1f : mc.player.getAttackCooldownProgress(0f);
        return spread(true, gg.pk.client.hud.PkHud.speed(), cd);
    }

    /** True while the crosshair sits on a living mob or player. */
    public static boolean onTarget() {
        MinecraftClient mc = MinecraftClient.getInstance();
        HitResult hit = mc.crosshairTarget;
        if (!(hit instanceof EntityHitResult eh)) return false;
        Entity e = eh.getEntity();
        return e instanceof LivingEntity le && le.isAlive();
    }

    public static int color(boolean target) {
        PkConfig c = PkConfig.get();
        Integer base = Colors.parseHex(target && c.crosshairHighlight ? c.crosshairTargetColor : c.crosshairColor);
        return Colors.withAlpha(base == null ? 0xFFFFFFFF : base, c.crosshairOpacity / 100f);
    }

    /** Draws the shape centred at (cx, cy) in the current matrix units. */
    public static void draw(DrawContext ctx, int cx, int cy, int color) {
        PkConfig c = PkConfig.get();
        List<Box> boxes = shapeCached(Style.byId(c.crosshairStyle), c.crosshairSize, c.crosshairGap + dynamicSpread(), c.crosshairThickness, c.crosshairDot);
        if (c.crosshairOutline) {
            int o = Colors.withAlpha(0xFF000000, 0.75f * ((color >>> 24) / 255f));
            for (Box b : boxes) ctx.fill(cx + b.x - 1, cy + b.y - 1, cx + b.x + b.w + 1, cy + b.y + b.h + 1, o);
        }
        for (Box b : boxes) ctx.fill(cx + b.x, cy + b.y, cx + b.x + b.w, cy + b.y + b.h, color);
    }

    /** In game: draw in real screen pixels so a 1 px line stays 1 px at every GUI scale. */
    public static void renderInGame(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        double s = mc.getWindow().getScaleFactor();
        int fw = mc.getWindow().getFramebufferWidth(), fh = mc.getWindow().getFramebufferHeight();
        ctx.getMatrices().push();
        ctx.getMatrices().scale((float) (1 / s), (float) (1 / s), 1f);
        draw(ctx, fw / 2, fh / 2, color(onTarget()));
        ctx.getMatrices().pop();
    }

    // ---------------------------------------------------------------- block outline

    /** The block outline colour, or the vanilla one when PK's is off. */
    public static int outlineColor(int vanilla) {
        PkConfig c = PkConfig.get();
        if (!c.blockOutlineCustom) return vanilla;
        Integer base = Colors.parseHex(c.blockOutlineColor);
        return Colors.withAlpha(base == null ? 0xFF000000 : base, c.blockOutlineOpacity / 100f);
    }
}
