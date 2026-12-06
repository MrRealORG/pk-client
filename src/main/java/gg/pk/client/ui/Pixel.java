package gg.pk.client.ui;

import gg.pk.client.theme.PkTheme;
import gg.pk.client.util.Colors;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;

/**
 * PK Pixel drawing kit (docs/CLIENT.md 3): solid fills on whole GUI pixels, 2-px bevels, hard 4-px drop shadows,
 * stepped corners. No gradients, no blur, no rounding. Pure draw calls, nothing allocated.
 */
public final class Pixel {
    private Pixel() {}

    // PK Pixel palette
    public static final int RED = 0xFFF2333F, RED_DARK = 0xFFAE252D, WHITE = 0xFFFFFFFF, GOLD = 0xFFF5C02E,
            GREEN = 0xFF2FA35A, SHADOW = 0x8C000000;
    /** Surface colours: dark by default, swapped by {@link #applyMode} for Light mode. Read them, don't cache them. */
    public static int BG = 0xFF121316, PANEL = 0xFF1C1D22, PANEL_HI = 0xFF25272D, MUTED = 0xFF8E8F9D, WELL = 0xFF0E0F12,
            /** Main text on panels (white in dark mode). */ INK = 0xFFFFFFFF,
            /** Secondary text. */ SOFT = 0xFFC9CAD3,
            /** Hovered row. */ HOT = 0xFF22242A,
            /** Hovered control. */ HOT2 = 0xFF30323A,
            /** Divider lines. */ RULE = 0xFF3A3C44,
            /** Idle icon tint. */ ICON_DIM = 0xFF8A8A92;
    private static boolean light;

    public static boolean isLight() { return light; }

    /** Switch the PK Pixel palette between dark (default) and light. Cheap: called whenever the setting may change. */
    public static void applyMode(boolean lightMode) {
        if (lightMode == light) return;
        light = lightMode;
        if (lightMode) {
            BG = 0xFFE9E6E0; PANEL = 0xFFF6F4F0; PANEL_HI = 0xFFE2DFD8; MUTED = 0xFF6E6F7A; WELL = 0xFFD6D3CB;
            INK = 0xFF17181C; SOFT = 0xFF3C3D46; HOT = 0xFFE6E2DA; HOT2 = 0xFFD8D4CB; RULE = 0xFFC8C4BB; ICON_DIM = 0xFF6E6F7A;
        } else {
            BG = 0xFF121316; PANEL = 0xFF1C1D22; PANEL_HI = 0xFF25272D; MUTED = 0xFF8E8F9D; WELL = 0xFF0E0F12;
            INK = 0xFFFFFFFF; SOFT = 0xFFC9CAD3; HOT = 0xFF22242A; HOT2 = 0xFF30323A; RULE = 0xFF3A3C44; ICON_DIM = 0xFF8A8A92;
        }
    }

    public static final Identifier ICONS32 = Identifier.of("pk-client", "textures/gui/pk_icons32.png");
    public static final Identifier ICONS16 = Identifier.of("pk-client", "textures/gui/pk_icons16.png");

    /** Category accents, same as tools/gen_pk_icons.py. Index = ModuleRegistry.Category ordinal. */
    public static final int[] CATEGORY = {0xFFF2333F, 0xFF35C3F3, 0xFFF2333F, 0xFFF5C02E, 0xFF2FA35A, 0xFFFF8A2A, 0xFFFF5FA2};

    /** Accent: PK red unless the player or the launcher theme chose another. */
    public static int accent() { return PkTheme.accent(); }

    public static int accentDark() {
        int a = accent();
        return a == RED ? RED_DARK : Colors.mix(a, 0xFF000000, 0.38f);
    }

    public static void rect(DrawContext ctx, int x, int y, int w, int h, int c) {
        if (w > 0 && h > 0) ctx.fill(x, y, x + w, y + h, c);
    }

    /** Hard drop shadow, offset down-right. */
    public static void shadow(DrawContext ctx, int x, int y, int w, int h, int off) {
        rect(ctx, x + off, y + off, w, h, SHADOW);
    }

    /**
     * Bevelled block: 2-px light top/left, 2-px dark bottom/right, 1-px stepped corners. {@code raised=false} draws
     * an inset well (bevel inverted).
     */
    public static void bevel(DrawContext ctx, int x, int y, int w, int h, int fill, boolean raised) {
        if (w < 6 || h < 6) { rect(ctx, x, y, w, h, fill); return; }
        int hi = Colors.mix(fill, 0xFFFFFFFF, 0.16f), lo = Colors.mix(fill, 0xFF000000, 0.42f);
        if (!raised) { int t = hi; hi = lo; lo = t; }
        // body with stepped (notched) corners
        rect(ctx, x + 1, y, w - 2, h, fill);
        rect(ctx, x, y + 1, 1, h - 2, fill);
        rect(ctx, x + w - 1, y + 1, 1, h - 2, fill);
        // bevel
        rect(ctx, x + 1, y, w - 2, 2, hi);
        rect(ctx, x, y + 1, 2, h - 2, hi);
        rect(ctx, x + 1, y + h - 2, w - 2, 2, lo);
        rect(ctx, x + w - 2, y + 1, 2, h - 2, lo);
    }

    /** Panel: hard 4-px shadow + raised bevel. */
    public static void panel(DrawContext ctx, int x, int y, int w, int h, int fill) {
        shadow(ctx, x, y, w, h, 4);
        bevel(ctx, x, y, w, h, fill, true);
    }

    /** 1-px frame (selection / focus). */
    public static void frame(DrawContext ctx, int x, int y, int w, int h, int c) {
        rect(ctx, x, y, w, 1, c);
        rect(ctx, x, y + h - 1, w, 1, c);
        rect(ctx, x, y + 1, 1, h - 2, c);
        rect(ctx, x + w - 1, y + 1, 1, h - 2, c);
    }

    /**
     * Button. Primary = accent block with a 2-px dark lip; secondary = panel block. Pressed moves down 1 px and the
     * lip disappears. Label in PK Blockletter, centred.
     */
    public static void button(DrawContext ctx, TextRenderer tr, int x, int y, int w, int h, String label,
                              boolean primary, boolean hover, boolean pressed, boolean active) {
        int fill = !active ? 0xFF2A2B31 : primary ? (hover ? Colors.mix(accent(), 0xFFFFFFFF, 0.1f) : accent())
                : (hover ? HOT2 : PANEL_HI);
        int lip = primary && active ? accentDark() : 0xFF0B0C0E;
        int dy = pressed ? 1 : 0;
        if (!pressed) rect(ctx, x + 1, y + h - 2, w - 2, 2, lip);
        shadow(ctx, x, y + dy, w, h - 2, 2);
        bevel(ctx, x, y + dy, w, h - 2, fill, true);
        int tc = active ? (primary ? Colors.readableTextOn(fill) : INK) : MUTED;
        int lw = PkFont.blockWidth(tr, label);
        PkFont.drawBlock(ctx, tr, label, x + (w - lw) / 2, y + dy + (h - 2 - 7) / 2, tc);
    }

    /** On/off switch, 20x10: off = well with grey knob left, on = accent with white knob right. */
    public static void toggle(DrawContext ctx, int x, int y, boolean on, float t) {
        int fill = on ? accent() : WELL;
        rect(ctx, x + 1, y, 18, 10, fill);
        rect(ctx, x, y + 1, 20, 8, fill);
        rect(ctx, x + 1, y + 8, 18, 2, on ? accentDark() : 0xFF050506);
        // knob steps in whole pixels (3 frames feel)
        int kx = x + 1 + Math.round(Math.max(0, Math.min(1, t)) * 10);
        rect(ctx, kx, y + 1, 8, 7, on ? WHITE : 0xFF6B6C78);
        rect(ctx, kx, y + 7, 8, 1, on ? 0xFFC9CAD3 : 0xFF4A4B55);
    }

    /** 32x32 icon from the PK atlas; {@code dim} draws it darker (off state). */
    public static void icon32(DrawContext ctx, int index, int x, int y, boolean dim) {
        int u = (index % PkIcons.COLUMNS) * 32, v = (index / PkIcons.COLUMNS) * 32;
        int color = dim ? 0xFF8A8A92 : 0xFFFFFFFF;
        ctx.drawTexture(RenderLayer::getGuiTextured, ICONS32, x, y, u, v, 32, 32, 32, 32,
                PkIcons.COLUMNS * 32, PkIcons.ROWS * 32, color);
    }

    /** 16x16 glyph from the PK atlas at {@code size} (16 or 32). */
    public static void icon16(DrawContext ctx, int index, int x, int y, int size, int color) {
        int u = (index % PkIcons.COLUMNS) * 16, v = (index / PkIcons.COLUMNS) * 16;
        ctx.drawTexture(RenderLayer::getGuiTextured, ICONS16, x, y, u, v, size, size, 16, 16,
                PkIcons.COLUMNS * 16, PkIcons.ROWS * 16, color);
    }

    /** Small tag/chip in Blockletter. Returns its width. */
    public static int chip(DrawContext ctx, TextRenderer tr, int x, int y, String text, int fill, int textColor) {
        int w = PkFont.blockWidth(tr, text) + 8;
        bevel(ctx, x, y, w, 12, fill, true);
        PkFont.drawBlock(ctx, tr, text, x + 4, y + 3, textColor);
        return w;
    }

    public static int chipWidth(TextRenderer tr, String text) { return PkFont.blockWidth(tr, text) + 8; }

    /** Big chunky heading: Blockletter at an integer scale with a hard pixel shadow. */
    public static void heading(DrawContext ctx, TextRenderer tr, String text, int x, int y, int scale, int color) {
        PkFont.drawBlockScaled(ctx, tr, text, x + scale, y + scale, scale, 0xC0000000);
        PkFont.drawBlockScaled(ctx, tr, text, x, y, scale, color);
    }

    /** Dashed pixel rule (2 on, 1 off). */
    public static void rule(DrawContext ctx, int x, int y, int w, int c) {
        for (int i = 0; i < w; i += 3) rect(ctx, x + i, y, Math.min(2, w - i), 1, c);
    }

    /** Ease for menu open/close: 3 hard steps (pixel feel) unless smooth is asked. */
    public static float steps(float t, int n) {
        t = Math.max(0, Math.min(1, t));
        return n <= 0 ? t : (float) Math.ceil(t * n) / n;
    }
}
