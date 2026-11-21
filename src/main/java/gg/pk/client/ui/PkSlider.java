package gg.pk.client.ui;

import gg.pk.client.theme.PkTheme;
import gg.pk.client.util.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;

/** Integer slider in PK style. Arrow keys work when focused (from SliderWidget). */
public class PkSlider extends SliderWidget {
    private final String label;
    private final int min, max;
    private final IntSupplier getter;
    private final IntConsumer setter;
    private final IntFunction<String> format;

    public PkSlider(int x, int y, int w, int h, String label, int min, int max, IntSupplier getter, IntConsumer setter, IntFunction<String> format) {
        super(x, y, w, h, Text.empty(), (getter.getAsInt() - min) / (double) (max - min));
        this.label = label;
        this.min = min;
        this.max = max;
        this.getter = getter;
        this.setter = setter;
        this.format = format;
        updateMessage();
    }

    private int current() { return min + (int) Math.round(this.value * (max - min)); }

    @Override
    protected void updateMessage() { setMessage(Text.literal(label + ": " + format.apply(current()))); }

    @Override
    protected void applyValue() { setter.accept(current()); }

    /** Re-reads the value (after a reset button). */
    public void refresh() {
        this.value = Math.max(0, Math.min(1, (getter.getAsInt() - min) / (double) (max - min)));
        updateMessage();
    }

    @Override
    public void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        boolean hot = isHovered() || isFocused();
        if (hot) PkDraw.soft(ctx, x, y, w, h, Colors.withAlpha(PkTheme.panelRaised(), 0.7f));
        if (isFocused()) PkDraw.outline(ctx, x, y, w, h, Colors.withAlpha(PkTheme.accent(), 0.6f));
        String text = getMessage().getString();
        int trackW = Math.max(30, Math.min(90, w / 2 - 8));
        int tx = x + w - trackW - 6;
        PkDraw.textFit(ctx, tr, text, x + 5, y + (h - 8) / 2, tx - x - 10, PkTheme.text());
        int ty = y + h / 2 - 1;
        PkDraw.rect(ctx, tx, ty, trackW, 3, PkTheme.border());
        int filled = (int) Math.round(trackW * this.value);
        PkDraw.rect(ctx, tx, ty, filled, 3, PkTheme.accent());
        int kx = tx + filled - 3;
        PkDraw.soft(ctx, Math.max(tx - 1, Math.min(tx + trackW - 5, kx)), y + h / 2 - 4, 6, 9, 0xFFFFFFFF);
    }
}
