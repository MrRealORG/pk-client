package gg.pk.client.ui;

import gg.pk.client.theme.PkTheme;
import gg.pk.client.util.Colors;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;

/** Drawing helpers for the PK UI kit. Solid fills and 1px borders only; no gradients. */
public final class PkDraw {
    public static final Identifier MARK = Identifier.of("pk-client", "textures/gui/mark.png");
    public static final Identifier ICONS = Identifier.of("pk-client", "textures/gui/icons.png");
    public static final int ICON_SHEET_W = 512;
    public static final int ICON_SHEET_H = 16;

    private PkDraw() {}

    public static void rect(DrawContext ctx, int x, int y, int w, int h, int color) {
        if (w <= 0 || h <= 0) return;
        ctx.fill(x, y, x + w, y + h, color);
    }

    public static void outline(DrawContext ctx, int x, int y, int w, int h, int color) {
        if (w <= 0 || h <= 0) return;
        ctx.fill(x, y, x + w, y + 1, color);
        ctx.fill(x, y + h - 1, x + w, y + h, color);
        ctx.fill(x, y + 1, x + 1, y + h - 1, color);
        ctx.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    /** Panel: fill a step lighter than the background, soft 1px border. Corners are trimmed for a softer look. */
    public static void panel(DrawContext ctx, int x, int y, int w, int h) { panel(ctx, x, y, w, h, PkTheme.panel()); }

    public static void panel(DrawContext ctx, int x, int y, int w, int h, int fill) {
        if (w < 3 || h < 3) { rect(ctx, x, y, w, h, fill); return; }
        float r = Math.min(4f, Math.min(w, h) / 2f);
        Round.fill(ctx, x, y, w, h, r, fill);
        Round.outline(ctx, x, y, w, h, r, PkTheme.border());
    }

    /** Solid rounded fill with no border (buttons, chips, stages). */
    public static void soft(DrawContext ctx, int x, int y, int w, int h, int fill) {
        if (w < 3 || h < 3) { rect(ctx, x, y, w, h, fill); return; }
        Round.fill(ctx, x, y, w, h, Math.min(3.5f, Math.min(w, h) / 2f), fill);
    }

    /** All PK text uses the smooth UI font (Inter). */
    public static void text(DrawContext ctx, TextRenderer tr, String s, int x, int y, int color) {
        PkFont.draw(ctx, tr, s, x, y, color);
    }

    public static void textCentered(DrawContext ctx, TextRenderer tr, String s, int cx, int y, int color) {
        PkFont.draw(ctx, tr, s, cx - PkFont.width(tr, s) / 2, y, color);
    }

    public static int width(TextRenderer tr, String s) { return PkFont.width(tr, s); }

    /** Draws text cut to maxWidth with an ellipsis so it never overflows its box. */
    public static void textFit(DrawContext ctx, TextRenderer tr, String s, int x, int y, int maxWidth, int color) {
        PkFont.draw(ctx, tr, ellipsize(tr, s, maxWidth), x, y, color);
    }

    public static String ellipsize(TextRenderer tr, String s, int maxWidth) {
        if (s == null) return "";
        if (maxWidth <= 0) return "";
        if (PkFont.width(tr, s) <= maxWidth) return s;
        String dots = "\u2026";
        int dw = PkFont.width(tr, dots);
        if (dw > maxWidth) return "";
        int lo = 0, hi = s.codePointCount(0, s.length());
        while (lo < hi) {                       // longest code-point-safe prefix that fits
            int mid = (lo + hi + 1) / 2;
            int end = s.offsetByCodePoints(0, mid);
            if (PkFont.width(tr, s.substring(0, end)) + dw <= maxWidth) lo = mid; else hi = mid - 1;
        }
        return s.substring(0, s.offsetByCodePoints(0, lo)).stripTrailing() + dots;
    }

    /** Skeleton placeholder: a calm pulsing solid block (alpha pulse, not a gradient). */
    public static void skeleton(DrawContext ctx, int x, int y, int w, int h) {
        float pulse = gg.pk.client.config.PkConfig.get().reduceMotion ? 0.5f
                : (float) (0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 300.0));
        int c = Colors.mix(PkTheme.panelRaised(), PkTheme.border(), pulse * 0.6f);
        soft(ctx, x, y, w, h, c);
    }

    /** PK Coins chip, right-aligned at xRight. Shows the real balance, or just "PK Coins" when unknown. Returns its width. */
    public static int coinChip(DrawContext ctx, TextRenderer tr, int xRight, int y, String text, boolean known) {
        int w = 9 + 4 + PkFont.width(tr, text) + 10;
        int x = xRight - w;
        soft(ctx, x, y, w, 13, gg.pk.client.theme.PkTheme.panelRaised());
        icon(ctx, gg.pk.client.ui.Icons.COIN, x + 4, y + 2, 9, known ? 0xFFF5B700 : gg.pk.client.theme.PkTheme.muted());
        text(ctx, tr, text, x + 16, y + 3, known ? gg.pk.client.theme.PkTheme.text() : gg.pk.client.theme.PkTheme.muted());
        return w;
    }

    public static void mark(DrawContext ctx, int x, int y, int size) {
        ctx.drawTexture(RenderLayer::getGuiTextured, MARK, x, y, 0f, 0f, size, size, 64, 64, 64, 64);
    }

    /** 16x16 pixel icon from the PK icon sheet, drawn at size (16 at scale 1). Tinted by color. */
    public static void icon(DrawContext ctx, int index, int x, int y, int size, int color) {
        ctx.drawTexture(RenderLayer::getGuiTextured, ICONS, x, y, index * 16f, 0f, size, size, 16, 16, ICON_SHEET_W, ICON_SHEET_H, color);
    }
}
