package gg.pk.client.ui;

import gg.pk.client.theme.PkTheme;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.screen.narration.NarrationPart;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;

/** A colour swatch button. Selected swatches get a white ring. */
public class PkSwatch extends PressableWidget {
    private final int color;
    private final BooleanSupplier selected;
    private final Runnable action;

    public PkSwatch(int x, int y, int size, int color, String name, BooleanSupplier selected, Runnable action) {
        super(x, y, size, size, Text.literal(name));
        this.color = color;
        this.selected = selected;
        this.action = action;
    }

    @Override
    public void onPress() { action.run(); }

    @Override
    public void playDownSound(SoundManager sm) { PkButton.playClick(sm); }

    @Override
    protected void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
        int x = getX(), y = getY(), s = getWidth();
        boolean sel = selected.getAsBoolean();
        if (sel || isFocused()) PkDraw.outline(ctx, x - 2, y - 2, s + 4, s + 4, sel ? 0xFFFFFFFF : PkTheme.accent());
        else if (isHovered()) PkDraw.outline(ctx, x - 1, y - 1, s + 2, s + 2, PkTheme.border());
        PkDraw.soft(ctx, x, y, s, s, color);
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder builder) {
        builder.put(NarrationPart.TITLE, getMessage());
    }
}
