package gg.pk.client.ui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.Locale;

/**
 * PK fonts, same as the PK Launcher site: Inter (SIL OFL) for text and PK Blockletter (SIL OFL, from the site)
 * for labels and buttons. Inter is rasterised for the current GUI scale, so every glyph lands on whole screen
 * pixels and stays sharp at any size. Vanilla screens keep the Minecraft font.
 */
public final class PkFont {
    private static final Identifier[] UI = new Identifier[7];
    private static final Identifier[] BOLD = new Identifier[13];
    public static final Identifier BLOCK = Identifier.of("pk-client", "block");

    static {
        for (int i = 1; i < UI.length; i++) UI[i] = Identifier.of("pk-client", "ui_" + i);
        for (int i = 1; i < BOLD.length; i++) BOLD[i] = Identifier.of("pk-client", "bold_" + i);
    }

    private PkFont() {}

    private static int guiScale() {
        double s = MinecraftClient.getInstance().getWindow().getScaleFactor();
        return (int) Math.max(1, Math.round(s));
    }

    private static Identifier uiId() { return UI[Math.min(UI.length - 1, guiScale())]; }

    private static Identifier boldId(float scale) {
        return BOLD[Math.max(1, Math.min(BOLD.length - 1, Math.round(guiScale() * scale)))];
    }

    public static Text ui(String s) { return Text.literal(s).setStyle(Style.EMPTY.withFont(uiId())); }

    public static Text bold(String s) { return Text.literal(s).setStyle(Style.EMPTY.withFont(boldId(1f))); }

    /** PK Blockletter: uppercase pixel letters, like the launcher's buttons and section labels. */
    public static Text block(String s) { return Text.literal(s.toUpperCase(Locale.ROOT)).setStyle(Style.EMPTY.withFont(BLOCK)); }

    public static int width(TextRenderer tr, String s) { return tr.getWidth(ui(s)); }

    public static int boldWidth(TextRenderer tr, String s) { return tr.getWidth(bold(s)); }

    public static int blockWidth(TextRenderer tr, String s) { return tr.getWidth(block(s)); }

    public static void draw(DrawContext ctx, TextRenderer tr, String s, int x, int y, int color) {
        if ((color >>> 24) < 4) return;
        ctx.drawText(tr, ui(s), x, y, color, false);
    }

    public static void drawBold(DrawContext ctx, TextRenderer tr, String s, int x, int y, int color) {
        if ((color >>> 24) < 4) return;
        ctx.drawText(tr, bold(s), x, y, color, false);
    }

    public static void drawBlock(DrawContext ctx, TextRenderer tr, String s, int x, int y, int color) {
        if ((color >>> 24) < 4) return;
        ctx.drawText(tr, block(s), x, y, color, false);
    }

    /** Block letters at a whole-number scale (pixel font stays crisp). */
    public static void drawBlockScaled(DrawContext ctx, TextRenderer tr, String s, int x, int y, int scale, int color) {
        if ((color >>> 24) < 4) return;
        ctx.getMatrices().push();
        ctx.getMatrices().translate(x, y, 0);
        ctx.getMatrices().scale(scale, scale, 1f);
        ctx.drawText(tr, block(s), 0, 0, color, false);
        ctx.getMatrices().pop();
    }

    /** Bold text at a scale (titles), rasterised for that size so it stays sharp. */
    public static void drawBoldScaled(DrawContext ctx, TextRenderer tr, String s, float x, float y, float scale, int color) {
        if ((color >>> 24) < 4) return;
        Text t = Text.literal(s).setStyle(Style.EMPTY.withFont(boldId(scale)));
        ctx.getMatrices().push();
        ctx.getMatrices().translate(x, y, 0);
        ctx.getMatrices().scale(scale, scale, 1f);
        ctx.drawText(tr, t, 0, 0, color, false);
        ctx.getMatrices().pop();
    }

    public static int boldScaledWidth(TextRenderer tr, String s, float scale) {
        return (int) Math.ceil(tr.getWidth(Text.literal(s).setStyle(Style.EMPTY.withFont(boldId(scale)))) * scale);
    }
}
