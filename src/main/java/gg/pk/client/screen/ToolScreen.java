package gg.pk.client.screen;

import gg.pk.client.config.PkConfig;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.theme.ThemeBackground;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.PkSlider;
import gg.pk.client.ui.PkSwatch;
import gg.pk.client.ui.PkToggle;
import gg.pk.client.ui.Round;
import gg.pk.client.util.Colors;
import gg.pk.client.util.Ease;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * A PK window with a preview or list on the left and scrolling settings on the right (same frame as the aim
 * editor). Subclasses fill the right column in {@link #build()} and draw the left side in {@link #drawLeft}.
 */
public abstract class ToolScreen extends Screen {
    protected final Screen parent;
    private final String heading;
    private long openedAt;
    protected int scroll, contentH;
    protected int wx, wy, ww, wh, lx, ly, lw, lh, rx, ry, rw, rh;
    private record Placed(ClickableWidget w, int relY) {}
    private final List<Placed> placed = new ArrayList<>();
    private final List<Object[]> labels = new ArrayList<>();   // {String|OrderedText, relY, wrapped}
    protected int cursor;

    protected ToolScreen(String title, String heading, Screen parent) {
        super(Text.literal(title));
        this.heading = heading;
        this.parent = parent;
    }

    /** Fill the right column with the builders below. */
    protected abstract void build();

    protected abstract void drawLeft(DrawContext ctx, int mouseX, int mouseY);

    /** Fraction of the content width the left side takes. */
    protected double leftShare() { return 0.5; }

    /** Extra widgets for the left side (added once per init). */
    protected void buildLeft() {}

    @Override
    protected void init() {
        if (openedAt == 0) openedAt = System.currentTimeMillis();
        ww = Math.min(width - 16, 540);
        wh = Math.min(height - 16, 320);
        wx = (width - ww) / 2;
        wy = (height - wh) / 2;
        addDrawableChild(new PkButton(wx + ww - 20, wy + 6, 16, 16, "\u00d7", PkButton.Style.GHOST, this::close));
        int top = wy + 36, bottom = wy + wh - 8;
        lx = wx + 8;
        ly = top;
        lw = (int) ((ww - 16) * leftShare());
        lh = bottom - top;
        rx = lx + lw + 10;
        ry = top;
        rw = wx + ww - 10 - rx;
        rh = bottom - top;
        placed.clear();
        labels.clear();
        cursor = 0;
        buildLeft();
        build();
        contentH = cursor;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentH - rh)));
        for (Placed p : placed) {
            int y = ry + p.relY - scroll;
            p.w.setY(y);
            p.w.visible = y >= ry && y + p.w.getHeight() <= ry + rh;
            addDrawableChild(p.w);
        }
    }

    // ---------------------------------------------------------------- builders

    protected void add(ClickableWidget w, int h) {
        w.setX(rx);
        w.setWidth(rw);
        w.setHeight(h);
        placed.add(new Placed(w, cursor));
        cursor += h + 3;
    }

    protected void addAt(ClickableWidget w, int relY) { placed.add(new Placed(w, relY)); }

    protected void toggle(String label, String hint, java.util.function.BooleanSupplier get, Consumer<Boolean> set) {
        add(new PkToggle(0, 0, 0, 0, label, hint, get, v -> { set.accept(v); PkConfig.save(); }), hint != null ? 24 : 18);
    }

    protected void slider(String label, int min, int max, java.util.function.IntSupplier get, java.util.function.IntConsumer set, java.util.function.IntFunction<String> fmt) {
        add(new PkSlider(0, 0, 0, 0, label, min, max, get, v -> { set.accept(v); PkConfig.save(); }, fmt), 18);
    }

    protected void label(String text) { label(text, false); }

    protected void label(String text, boolean wrap) {
        if (wrap) {
            var lines = textRenderer.wrapLines(PkFont.ui(text), rw - 4);
            for (var l : lines) { labels.add(new Object[]{l, cursor + 2, Boolean.TRUE}); cursor += 10; }
            cursor += 4;
            return;
        }
        cursor += 3;
        labels.add(new Object[]{text.toUpperCase(java.util.Locale.ROOT), cursor, Boolean.FALSE});
        cursor += 12;
    }

    protected void swatches(int[] colors, Supplier<Integer> get, Consumer<Integer> set) {
        int s = 12, gap = 7, x = rx + 3;
        for (int col : colors) {
            if (x + s > rx + rw) { cursor += s + gap; x = rx + 3; }
            int argb = 0xFF000000 | col;
            String hex = Colors.toHex(col);
            PkSwatch w = new PkSwatch(x, 0, s, argb, hex, () -> (get.get() & 0xFFFFFF) == col, () -> set.accept(col));
            placed.add(new Placed(w, cursor + 2));
            x += s + gap;
        }
        cursor += s + 8;
    }

    protected PkButton button(String text, PkButton.Style style, int x, int relY, Runnable r) {
        int w = PkFont.width(textRenderer, text) + 22;
        PkButton b = new PkButton(x, 0, w, 16, text, style, r);
        placed.add(new Placed(b, relY));
        return b;
    }

    protected void button(String text, PkButton.Style style, Runnable r) {
        button(text, style, rx, cursor, r);
        cursor += 20;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (mx >= rx && contentH > rh) {
            scroll += (int) Math.round(-v * 20);
            clearAndInit();
            return true;
        }
        return super.mouseScrolled(mx, my, h, v);
    }

    @Override
    public void close() { client.setScreen(parent); }

    @Override
    public boolean shouldPause() { return false; }

    // ---------------------------------------------------------------- drawing

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float p = PkConfig.get().reduceMotion ? 1f : Ease.progress(openedAt, 180);
        if (client.world == null) {
            if (ThemeBackground.current() == ThemeBackground.Theme.WORLD) {
                renderPanoramaBackground(ctx, delta);
                gg.pk.client.visual.PkBlur.behindMenu(ctx);
                ctx.fill(0, 0, width, height, Colors.withAlpha(PkTheme.background(), 0.55f));
            } else ThemeBackground.render(ctx, ThemeBackground.current(), 0, 0, width, height, ThemeBackground.time());
        } else {
            gg.pk.client.visual.PkBlur.behindMenu(ctx);
            ctx.fill(0, 0, width, height, Colors.withAlpha(0xFF000000, 0.35f * p));
        }
        TextRenderer tr = textRenderer;
        Round.fill(ctx, wx, wy, ww, wh, 7, Colors.withAlpha(PkTheme.background(), 0.95f));
        Round.outline(ctx, wx, wy, ww, wh, 7, PkTheme.border());
        PkDraw.mark(ctx, wx + 8, wy + 7, 14);
        PkFont.drawBlock(ctx, tr, heading, wx + 26, wy + 11, 0xFFF3F1EE);
        ctx.fill(wx + 1, wy + 27, wx + ww - 1, wy + 28, PkTheme.border());

        drawLeft(ctx, mouseX, mouseY);

        for (Object[] l : labels) {
            int y = ry + (int) l[1] - scroll;
            if (y < ry || y + 9 > ry + rh) continue;
            if ((Boolean) l[2]) ctx.drawText(tr, (net.minecraft.text.OrderedText) l[0], rx + 3, y, PkTheme.muted(), false);
            else PkDraw.text(ctx, tr, (String) l[0], rx + 3, y, PkTheme.muted());
        }
        if (contentH > rh) {
            int barH = Math.max(16, rh * rh / contentH);
            int barY = ry + (int) ((rh - barH) * (scroll / (double) (contentH - rh)));
            Round.fill(ctx, wx + ww - 5, barY, 2, barH, 1, PkTheme.border());
        }
    }
}
