package gg.pk.client.ui;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Smooth UI font (Inter, SIL Open Font License) for PK screens. Vanilla screens keep the Minecraft font. */
public final class PkFont {
    public static final Identifier UI = Identifier.of("pk-client", "ui");
    public static final Identifier BOLD = Identifier.of("pk-client", "bold");

    private PkFont() {}

    public static Text ui(String s) { return Text.literal(s).setStyle(Style.EMPTY.withFont(UI)); }

    public static Text bold(String s) { return Text.literal(s).setStyle(Style.EMPTY.withFont(BOLD)); }

    public static int width(TextRenderer tr, String s) { return tr.getWidth(ui(s)); }

    public static int boldWidth(TextRenderer tr, String s) { return tr.getWidth(bold(s)); }

    public static void draw(DrawContext ctx, TextRenderer tr, String s, int x, int y, int color) {
        ctx.drawText(tr, ui(s), x, y, color, false);
    }

    public static void drawBold(DrawContext ctx, TextRenderer tr, String s, int x, int y, int color) {
        ctx.drawText(tr, bold(s), x, y, color, false);
    }

    /** Bold text drawn at a scale (for titles), top-left at x, y. */
    public static void drawBoldScaled(DrawContext ctx, TextRenderer tr, String s, float x, float y, float scale, int color) {
        ctx.getMatrices().push();
        ctx.getMatrices().translate(x, y, 0);
        ctx.getMatrices().scale(scale, scale, 1f);
        ctx.drawText(tr, bold(s), 0, 0, color, false);
        ctx.getMatrices().pop();
    }
}
