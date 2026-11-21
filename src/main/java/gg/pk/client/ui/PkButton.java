package gg.pk.client.ui;

import gg.pk.client.config.PkConfig;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.util.Colors;
import gg.pk.client.util.Ease;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

/** PK button. Keyboard and controller friendly (Tab focus, Enter/Space press). */
public class PkButton extends PressableWidget {
    public enum Style { PRIMARY, SECONDARY, GHOST, RAIL, DANGER }

    private final Runnable action;
    private Style style;
    private boolean selected;
    private int icon = -1;
    private String subtitle;
    private float hover;
    private long lastFrame = System.currentTimeMillis();

    public PkButton(int x, int y, int w, int h, String label, Style style, Runnable action) {
        super(x, y, w, h, Text.literal(label));
        this.style = style;
        this.action = action;
    }

    public PkButton icon(int index) { this.icon = index; return this; }

    public PkButton subtitle(String s) { this.subtitle = s; return this; }

    public PkButton selected(boolean s) { this.selected = s; return this; }

    public boolean isSelected() { return selected; }

    public PkButton style(Style s) { this.style = s; return this; }

    public boolean hasIcon() { return icon >= 0; }

    @Override
    public void onPress() {
        if (action != null) action.run();
    }

    @Override
    public void playDownSound(SoundManager sm) { playClick(sm); }

    public static void playClick(SoundManager sm) {
        if (!PkConfig.get().uiSounds) return;
        sm.play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK.value(), 1.0f, 0.25f));
    }

    @Override
    protected void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        boolean hot = this.active && (this.isHovered() || this.isFocused());
        hover = Ease.approach(hover, hot ? 1f : 0f, now - lastFrame, 150f);
        lastFrame = now;
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        int accent = PkTheme.accent();
        int textColor = PkTheme.text();
        switch (style) {
            case PRIMARY -> {
                int fill = this.active ? Colors.mix(accent, Colors.lighten(accent, 24), hover) : PkTheme.panelRaised();
                PkDraw.soft(ctx, x, y, w, h, fill);
                textColor = this.active ? Colors.readableTextOn(fill) : PkTheme.muted();
            }
            case SECONDARY -> {
                int fill = Colors.mix(PkTheme.panelRaised(), Colors.lighten(PkTheme.panelRaised(), 14), hover);
                PkDraw.panel(ctx, x, y, w, h, fill);
                if (!this.active) textColor = PkTheme.muted();
            }
            case DANGER -> {
                int fill = Colors.mix(PkTheme.panelRaised(), Colors.lighten(PkTheme.panelRaised(), 14), hover);
                PkDraw.panel(ctx, x, y, w, h, fill);
                textColor = this.active ? 0xFFFF6B73 : PkTheme.muted();
            }
            case GHOST -> {
                if (hover > 0.01f) PkDraw.soft(ctx, x, y, w, h, Colors.withAlpha(PkTheme.panelRaised(), hover));
                if (!this.active) textColor = PkTheme.muted();
            }
            case RAIL -> {
                if (selected) {
                    PkDraw.soft(ctx, x, y, w, h, PkTheme.panelRaised());
                    PkDraw.rect(ctx, x, y + 2, 2, h - 4, accent);
                } else if (hover > 0.01f) {
                    PkDraw.soft(ctx, x, y, w, h, Colors.withAlpha(PkTheme.panelRaised(), hover * 0.8f));
                }
                textColor = selected ? PkTheme.text() : Colors.mix(PkTheme.muted(), PkTheme.text(), hover);
            }
        }
        if (this.isFocused() && style != Style.RAIL) PkDraw.outline(ctx, x - 1, y - 1, w + 2, h + 2, Colors.withAlpha(accent, 0.8f));

        String label = getMessage().getString();
        int iconSize = h >= 16 ? 9 : Math.max(7, h - 6);
        boolean hasIcon = icon >= 0;
        int pad = style == Style.RAIL ? 6 : 6;
        if (style == Style.RAIL || subtitle != null) {
            int tx = x + pad;
            if (hasIcon) {
                PkDraw.icon(ctx, icon, tx, y + (h - iconSize) / 2, iconSize, selected ? accent : textColor);
                tx += iconSize + 5;
            }
            if (subtitle != null && h >= 24) {
                PkDraw.textFit(ctx, tr, label, tx, y + h / 2 - 9, x + w - tx - 4, textColor);
                PkDraw.textFit(ctx, tr, subtitle, tx, y + h / 2 + 1, x + w - tx - 4, Colors.withAlpha(textColor, 0.75f));
            } else {
                PkDraw.textFit(ctx, tr, label, tx, y + (h - 8) / 2, x + w - tx - 4, textColor);
            }
        } else {
            int lw = Math.min(PkFont.width(tr, label), w - 8 - (hasIcon ? iconSize + 4 : 0));
            int total = lw + (hasIcon ? iconSize + 4 : 0);
            int tx = x + (w - total) / 2;
            if (hasIcon) {
                PkDraw.icon(ctx, icon, tx, y + (h - iconSize) / 2, iconSize, textColor);
                tx += iconSize + 4;
            }
            PkDraw.textFit(ctx, tr, label, tx, y + (h - 8) / 2, lw, textColor);
        }
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder builder) {
        this.appendDefaultNarrations(builder);
    }
}
