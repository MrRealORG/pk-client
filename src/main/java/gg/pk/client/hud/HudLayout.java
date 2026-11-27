package gg.pk.client.hud;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Where every HUD item sits. A moved item is saved as a fraction of the free space on each axis (0 = left/top edge,
 * 1 = right/bottom edge) plus its own size, so it keeps hugging the same edge when the window or GUI scale changes.
 * Items never moved use the default layout: a stack top left, effects and armor on the right, keys bottom right.
 */
public final class HudLayout {
    public static final float MIN_SCALE = 0.5f, MAX_SCALE = 2f;
    public static final int MARGIN = 4, GAP = 2;

    private static final HudElement[] LEFT_STACK = {
            HudElement.FPS, HudElement.CPS, HudElement.PING, HudElement.SPEED, HudElement.CLOCK, HudElement.DAY,
            HudElement.BIOME, HudElement.MEMORY, HudElement.SERVER, HudElement.COMBO, HudElement.REACH, HudElement.ITEMS, HudElement.COORDS};

    private HudLayout() {}

    /** One item on screen, in GUI pixels. {@code w,h} are the unscaled box size; {@code s} its scale. */
    public record Placed(HudElement e, float x, float y, int w, int h, float s) {
        public float sw() { return w * s; }
        public float sh() { return h * s; }
        public float right() { return x + sw(); }
        public float bottom() { return y + sh(); }
        public boolean contains(double mx, double my) { return mx >= x && my >= y && mx < right() && my < bottom(); }
        public Placed at(float nx, float ny) { return new Placed(e, nx, ny, w, h, s); }
        public Placed scaled(float ns) { return new Placed(e, x, y, w, h, ns); }
    }

    public static float globalScale() { return PkConfig.get().hudScale / 100f; }

    public static float itemScale(HudElement e) {
        float[] v = PkConfig.get().hudLayout.get(e.id);
        return v == null ? 1f : v[2];
    }

    public static List<Placed> place(MinecraftClient mc, int sw, int sh, boolean preview) {
        TextRenderer tr = mc.textRenderer;
        var saved = PkConfig.get().hudLayout;
        float g = globalScale();
        List<Placed> out = new ArrayList<>();
        // Moved items first, so items still in their default spot can step around them.
        List<HudElement> order = new ArrayList<>();
        for (HudElement e : HudElement.values()) if (saved.containsKey(e.id)) order.add(e);
        for (HudElement e : LEFT_STACK) if (!saved.containsKey(e.id)) order.add(e);
        for (HudElement e : HudElement.values()) if (!order.contains(e)) order.add(e);
        float stackY = MARGIN, rightY = MARGIN;
        for (HudElement e : order) {
            if (!e.enabled()) continue;
            int[] size = e.size(mc, tr, preview);
            if (size == null) continue;
            float[] v = saved.get(e.id);
            float s = g * (v == null ? 1f : v[2]);
            float w = size[0] * s, h = size[1] * s;
            float x, y;
            if (v != null) {
                x = v[0] * Math.max(0, sw - w);
                y = v[1] * Math.max(0, sh - h);
            } else if (e == HudElement.PARTY) {
                String corner = gg.pk.client.PkClient.party().overlay().corner();
                boolean right = "tr".equals(corner) || "br".equals(corner);
                boolean bottom = "bl".equals(corner) || "br".equals(corner);
                x = right ? sw - MARGIN - w : MARGIN;
                y = bottom ? freeYFromBottom(out, x, sh - MARGIN - h, w, h) : freeY(out, x, MARGIN, w, h);
            } else if (e == HudElement.POTIONS) {
                x = sw - MARGIN - w;
                y = rightY;
                rightY += h + MARGIN;
            } else if (e == HudElement.ARMOR) {
                x = sw - MARGIN - w;
                y = Math.max(rightY, sh / 2f - h / 2f);
            } else if (e == HudElement.COMPASS) {
                x = (sw - w) / 2f;
                y = MARGIN;
            } else if (e == HudElement.KEYSTROKES) {
                x = sw - MARGIN - w;
                y = sh - MARGIN - h;
            } else {
                x = MARGIN;
                y = freeY(out, x, stackY, w, h);
                stackY = y + h + GAP;
            }
            out.add(new Placed(e, x, y, size[0], size[1], s));
        }
        // keep the default stack order stable no matter the enum order
        out.sort((a, b) -> Integer.compare(order(a.e()), order(b.e())));
        return out;
    }

    /** The first y at or below {@code y} where a w*h box at x overlaps nothing already placed. */
    static float freeY(List<Placed> placed, float x, float y, float w, float h) {
        boolean moved = true;
        int guard = 0;
        while (moved && guard++ < 64) {
            moved = false;
            for (Placed p : placed) {
                if (x < p.right() + GAP && x + w + GAP > p.x() && y < p.bottom() + GAP && y + h + GAP > p.y()) {
                    y = p.bottom() + GAP;
                    moved = true;
                }
            }
        }
        return y;
    }

    private static float freeYFromBottom(List<Placed> placed, float x, float y, float w, float h) {
        boolean moved = true;
        int guard = 0;
        while (moved && guard++ < 64) {
            moved = false;
            for (Placed p : placed) {
                if (x < p.right() + GAP && x + w + GAP > p.x() && y < p.bottom() + GAP && y + h + GAP > p.y()) {
                    y = p.y() - GAP - h;
                    moved = true;
                }
            }
        }
        return Math.max(MARGIN, y);
    }

    private static int order(HudElement e) {
        for (int i = 0; i < LEFT_STACK.length; i++) if (LEFT_STACK[i] == e) return i;
        return LEFT_STACK.length + e.ordinal();
    }

    /** Saves an item where it is now (as fractions, so it follows its nearest edge on resize). */
    public static void save(Placed p, int sw, int sh) {
        float fx = sw - p.sw() <= 0 ? 0 : p.x() / (sw - p.sw());
        float fy = sh - p.sh() <= 0 ? 0 : p.y() / (sh - p.sh());
        float own = p.s() / globalScale();
        PkConfig.get().hudLayout.put(p.e().id, new float[]{clamp01(fx), clamp01(fy), clampScale(own)});
    }

    public static void reset() { PkConfig.get().hudLayout.clear(); }

    public static void draw(DrawContext ctx, MinecraftClient mc, Placed p, boolean preview) {
        ctx.getMatrices().push();
        ctx.getMatrices().translate(p.x(), p.y(), 0);
        ctx.getMatrices().scale(p.s(), p.s(), 1f);
        p.e().draw(ctx, mc, mc.textRenderer, p.w(), p.h(), preview);
        ctx.getMatrices().pop();
    }

    static float clamp01(float v) { return Float.isNaN(v) ? 0 : Math.max(0, Math.min(1, v)); }

    public static float clampScale(float v) { return Float.isNaN(v) ? 1 : Math.max(MIN_SCALE, Math.min(MAX_SCALE, v)); }
}
