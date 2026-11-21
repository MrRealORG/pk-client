package gg.pk.client.ui;

import gg.pk.client.config.PkConfig;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.util.Colors;
import gg.pk.client.util.Ease;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Minimal rounded see-through button for the PK main menu. Smooth font, soft hover (fill brightens, thin white
 * edge fades in). Primary buttons are filled with the accent colour. Solid colours only.
 */
public class GlassButton extends PressableWidget {
    private final Runnable action;
    private boolean primary;
    private int icon = -1;
    private Identifier sprite;
    private boolean iconOnly;
    private String detail;
    private float hover;
    private long last = System.currentTimeMillis();
    private long appearAt;          // entrance animation start; 0 = no animation
    private float fade = 1f;

    public GlassButton(int x, int y, int w, int h, String label, Runnable action) {
        super(x, y, w, h, Text.literal(label));
        this.action = action;
    }

    public GlassButton primary() { this.primary = true; return this; }
    public GlassButton icon(int i) { this.icon = i; return this; }
    public GlassButton sprite(Identifier id) { this.sprite = id; return this; }
    /** Square icon button; the label becomes the tooltip. */
    public GlassButton iconOnly() { this.iconOnly = true; setTooltip(Tooltip.of(getMessage())); return this; }
    /** Glide up and fade in, starting delayMs from now (skipped with Reduce motion). */
    public GlassButton appear(long delayMs) {
        if (!PkConfig.get().reduceMotion) appearAt = System.currentTimeMillis() + delayMs;
        return this;
    }

    private int f(int color) {
        if (fade >= 1f) return color;
        int a = (int) ((color >>> 24) * fade);
        return (a << 24) | (color & 0xFFFFFF);
    }

    /** Small muted text after the label (e.g. the world name on Continue). */
    public GlassButton detail(String d) { this.detail = d; return this; }

    @Override
    public void onPress() { if (action != null) action.run(); }

    @Override
    public void playDownSound(SoundManager sm) { PkButton.playClick(sm); }

    @Override
    protected void renderWidget(DrawContext ctx, int mouseX, int mouseY, float delta) {
        long now = System.currentTimeMillis();
        boolean hot = this.active && (this.isHovered() || this.isFocused());
        hover = PkConfig.get().reduceMotion ? (hot ? 1f : 0f) : Ease.approach(hover, hot ? 1f : 0f, now - last, 140f);
        last = now;
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        fade = 1f;
        int slide = 0;
        if (appearAt != 0) {
            float t = Math.max(0f, Math.min(1f, (now - appearAt) / 380f));
            if (t >= 1f) appearAt = 0;
            fade = Ease.outCubic(t);
            slide = Math.round((1 - fade) * 8);
            if (fade < 0.06f) return;
        }
        int x = getX(), y = getY() + slide, w = getWidth(), h = getHeight();
        float r = Math.min(5f, h / 2f);
        int text;
        if (primary && this.active) {
            int fill = Colors.mix(PkTheme.accent(), Colors.lighten(PkTheme.accent(), 22), hover);
            Round.fill(ctx, x, y, w, h, r, f(fill));
            text = Colors.readableTextOn(fill);
        } else {
            float a = this.active ? 0.42f + 0.18f * hover : 0.28f;
            Round.fill(ctx, x, y, w, h, r, f(Colors.withAlpha(0xFF0E0F12, a)));
            if (hover > 0.01f) Round.fill(ctx, x, y, w, h, r, f(Colors.withAlpha(0xFFFFFFFF, 0.08f * hover)));
            Round.outline(ctx, x, y, w, h, r, f(Colors.withAlpha(0xFFFFFFFF, 0.10f + 0.22f * hover)));
            text = this.active ? 0xFFFFFFFF : 0xFF7E828A;
        }
        if (this.isFocused() && !this.isHovered()) Round.outline(ctx, x - 1, y - 1, w + 2, h + 2, r + 1, PkTheme.accent());

        text = f(text);
        int is = Math.min(10, h - 8);
        if (iconOnly) {
            int ix = x + (w - is) / 2, iy = y + (h - is) / 2;
            if (sprite != null) ctx.drawGuiTexture(net.minecraft.client.render.RenderLayer::getGuiTextured, sprite, x + (w - 13) / 2, y + (h - 13) / 2, 13, 13);
            else if (icon >= 0) PkDraw.icon(ctx, icon, ix, iy, is, text);
            return;
        }
        String label = getMessage().getString();
        int lw = PkFont.width(tr, label);
        int dw = detail != null ? PkFont.width(tr, "  " + detail) : 0;
        int iw = icon >= 0 ? is + 5 : 0;
        int room = w - 12 - iw;
        String d = detail;
        if (lw + dw > room && d != null) {
            d = PkDraw.ellipsize(tr, d, Math.max(0, room - lw - PkFont.width(tr, "  ")));
            dw = d.isEmpty() ? 0 : PkFont.width(tr, "  " + d);
        }
        int total = iw + Math.min(lw, room) + dw;
        int tx = x + (w - total) / 2;
        int ty = y + (h - 9) / 2;
        if (icon >= 0) { PkDraw.icon(ctx, icon, tx, y + (h - is) / 2, is, text); tx += iw; }
        PkFont.draw(ctx, tr, lw > room ? PkDraw.ellipsize(tr, label, room) : label, tx, ty, text);
        if (d != null && !d.isEmpty()) PkFont.draw(ctx, tr, "  " + d, tx + lw, ty, Colors.withAlpha(text, 0.7f));
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder b) { appendDefaultNarrations(b); }
}
