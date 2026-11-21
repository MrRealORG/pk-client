package gg.pk.client.ui;

import gg.pk.client.theme.PkTheme;
import gg.pk.client.util.Colors;
import gg.pk.client.util.Ease;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.screen.narration.NarrationPart;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** A labelled on/off switch row. The knob slides (150 ms) unless Reduce motion is on. */
public class PkToggle extends PressableWidget {
    private final BooleanSupplier getter;
    private final Consumer<Boolean> setter;
    private final String hint;
    private float knob;
    private float hover;
    private long lastFrame = System.currentTimeMillis();

    public PkToggle(int x, int y, int w, int h, String label, String hint, BooleanSupplier getter, Consumer<Boolean> setter) {
        super(x, y, w, h, Text.literal(label));
        this.getter = getter;
        this.setter = setter;
        this.hint = hint;
        this.knob = getter.getAsBoolean() ? 1f : 0f;
    }

    @Override
    public void onPress() { setter.accept(!getter.getAsBoolean()); }

    @Override
    public void playDownSound(SoundManager sm) { PkButton.playClick(sm); }

    @Override
    protected void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        float dt = now - lastFrame;
        lastFrame = now;
        boolean on = getter.getAsBoolean();
        knob = Ease.approach(knob, on ? 1f : 0f, dt, 150f);
        hover = Ease.approach(hover, (isHovered() || isFocused()) ? 1f : 0f, dt, 150f);
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        if (hover > 0.01f) PkDraw.soft(ctx, x, y, w, h, Colors.withAlpha(PkTheme.panelRaised(), hover * 0.7f));
        if (isFocused()) PkDraw.outline(ctx, x, y, w, h, Colors.withAlpha(PkTheme.accent(), 0.6f));

        int sw = 18, sh = 10;
        int sx = x + w - sw - 5, sy = y + (h - sh) / 2;
        int track = Colors.mix(PkTheme.border(), PkTheme.accent(), Ease.outCubic(knob));
        PkDraw.soft(ctx, sx, sy, sw, sh, active ? track : PkTheme.panelRaised());
        int kx = sx + 1 + Math.round((sw - 10) * Ease.outCubic(knob));
        PkDraw.soft(ctx, kx, sy + 1, 8, sh - 2, 0xFFFFFFFF);

        int textMax = sx - x - 10;
        int labelColor = active ? PkTheme.text() : PkTheme.muted();
        if (hint != null && h >= 22) {
            PkDraw.textFit(ctx, tr, getMessage().getString(), x + 5, y + h / 2 - 9, textMax, labelColor);
            PkDraw.textFit(ctx, tr, hint, x + 5, y + h / 2 + 1, textMax, PkTheme.muted());
        } else {
            PkDraw.textFit(ctx, tr, getMessage().getString(), x + 5, y + (h - 8) / 2, textMax, labelColor);
        }
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder builder) {
        builder.put(NarrationPart.TITLE, Text.literal(getMessage().getString() + (getter.getAsBoolean() ? ": on" : ": off")));
    }
}
