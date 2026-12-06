package gg.pk.client.splash;

import gg.pk.client.config.PkConfig;
import gg.pk.client.theme.PkTheme;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;

/**
 * PK co-branding for Mojang's loading screen. Fonts and resource textures aren't loaded yet during the first load,
 * so the PK wordmark, labels and digits are pre-rendered images read straight from the mod jar (like Mojang's logo).
 */
public final class PkSplash {
    private static final Logger LOG = LoggerFactory.getLogger("PK Client");
    static final Identifier WORDMARK = Identifier.of("pk-client", "splash/wordmark");
    static final Identifier LABELS = Identifier.of("pk-client", "splash/labels");
    static final Identifier DIGITS = Identifier.of("pk-client", "splash/digits");
    // sizes of the generated images (tools/gen_assets.py)
    static final int WORDMARK_W = 876, WORDMARK_H = 96;
    static final int LABELS_W = 368, LABELS_H = 168, LABEL_ROW = 56;
    static final int[] LABEL_WIDTHS = {273, 358, 256};
    static final int DIGITS_W = 352, DIGITS_H = 56, DIGIT_CELL = 32;
    static final int[] DIGIT_WIDTHS = {26, 16, 24, 25, 26, 24, 25, 23, 25, 25, 40};

    private static boolean ready;

    private PkSplash() {}

    public static boolean active() { return ready && !PkConfig.get().classicLoadingScreen; }

    /** Called from SplashOverlay.init on the render thread. Failure means the classic screen is used. */
    public static void registerTextures(TextureManager tm) {
        try {
            tm.registerTexture(WORDMARK, load("splash_wordmark.png"));
            tm.registerTexture(LABELS, load("splash_labels.png"));
            tm.registerTexture(DIGITS, load("splash_digits.png"));
            ready = true;
        } catch (Exception e) {
            ready = false;
            LOG.warn("PK loading screen images could not load; using the classic loading screen", e);
        }
    }

    private static NativeImageBackedTexture load(String name) throws Exception {
        try (InputStream in = PkSplash.class.getResourceAsStream("/assets/pk-client/textures/gui/" + name)) {
            if (in == null) throw new IllegalStateException("missing " + name);
            return new NativeImageBackedTexture(NativeImage.read(in));
        }
    }

    public static int background() { return PkTheme.background(); }

    private static int white(float alpha) {
        int a = Math.round(Math.max(0f, Math.min(1f, alpha)) * 255f);
        return (a << 24) | 0xFFFFFF;
    }

    /** Draws "[P] PK LAUNCHER · PK Client" between the Mojang logo and the progress bar, smaller than Mojang's logo. */
    public static void drawWordmark(DrawContext ctx, int screenW, int screenH, float alpha) {
        if (alpha <= 0.01f) return;
        double d = Math.min(screenW * 0.75, screenH) * 0.25;   // vanilla logo height
        int logoBottom = (int) (screenH * 0.5) + (int) (d * 0.5);
        int barTop = (int) (screenH * 0.8325) - 5;
        int h = Math.max(6, (int) Math.round(d * 0.26));
        int space = barTop - logoBottom;
        if (space < h + 4) h = Math.max(4, space - 4);
        int w = (int) Math.round(h * (WORDMARK_W / (double) WORDMARK_H));
        if (w > screenW - 16) { w = screenW - 16; h = (int) Math.round(w * (WORDMARK_H / (double) WORDMARK_W)); }
        int x = (screenW - w) / 2;
        int y = logoBottom + (space - h) / 2;
        ctx.drawTexture(RenderLayer::getGuiTextured, WORDMARK, x, y, 0f, 0f, w, h, WORDMARK_W, WORDMARK_H, WORDMARK_W, WORDMARK_H, white(alpha));
    }

    /** PK-red progress bar with the real percentage and a plain-words step. */
    public static void drawProgress(DrawContext ctx, int minX, int minY, int maxX, int maxY, float progress, float opacity) {
        if (opacity <= 0.01f) return;
        progress = Math.max(0f, Math.min(1f, progress));
        int width = maxX - minX;
        int cy = (minY + maxY) / 2;
        int barH = Math.max(2, (maxY - minY) / 3);
        int top = cy - barH / 2;
        int a = Math.round(opacity * 255f) << 24;
        // rounded track and fill (pill ends), no gradient
        float r = barH / 2f;
        gg.pk.client.ui.Round.fill(ctx, minX, top, width, barH, r, a | (gg.pk.client.util.Colors.lighten(PkTheme.background(), 26) & 0xFFFFFF));
        float filled = width * progress;
        if (filled >= 1f) gg.pk.client.ui.Round.fill(ctx, minX, top, Math.max(barH, filled), barH, r, a | (PkTheme.accent() & 0xFFFFFF));

        int textH = Math.max(5, maxY - minY - 1);         // about the old bar height
        float scale = textH / (float) LABEL_ROW;
        // percentage, right-aligned under the bar end
        int pct = Math.round(progress * 100f);
        String s = pct + "%";
        int total = 0;
        for (char ch : s.toCharArray()) total += Math.round(glyphW(ch) * scale) + 1;
        int x = maxX - total;
        int y = top + barH + 3;
        for (char ch : s.toCharArray()) {
            int idx = ch == '%' ? 10 : ch - '0';
            int gw = Math.round(DIGIT_CELL * scale);
            ctx.drawTexture(RenderLayer::getGuiTextured, DIGITS, x, y, idx * DIGIT_CELL, 0f, gw, textH, DIGIT_CELL, LABEL_ROW, DIGITS_W, DIGITS_H, white(opacity * 0.75f));
            x += Math.round(glyphW(ch) * scale) + 1;
        }
        // step label, left-aligned
        int row = progress < 0.2f ? 0 : (progress < 0.92f ? 1 : 2);
        int lw = Math.round(LABEL_WIDTHS[row] * scale) + 2;
        int lwSrc = Math.min(LABELS_W, LABEL_WIDTHS[row] + 2);
        ctx.drawTexture(RenderLayer::getGuiTextured, LABELS, minX, y, 0f, row * LABEL_ROW, lw, textH, lwSrc, LABEL_ROW, LABELS_W, LABELS_H, white(opacity * 0.75f));
    }

    private static int glyphW(char ch) { return DIGIT_WIDTHS[ch == '%' ? 10 : ch - '0']; }
}
