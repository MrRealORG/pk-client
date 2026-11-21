package gg.pk.client.ui;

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

/**
 * The PK Launcher button look: a solid block with a darker bottom edge and a light top line, a cut corner,
 * PK Blockletter label. LAUNCH style has the red play square; TILE is an icon-only square.
 */
public class BlockButton extends PressableWidget {
    public enum Kind { LAUNCH, TILE, ACCENT }

    private final Runnable action;
    private final Kind kind;
    private int icon = -1;
    private float hover;
    private long last = System.currentTimeMillis();

    public BlockButton(int x, int y, int w, int h, String label, Kind kind, Runnable action) {
        super(x, y, w, h, Text.literal(label));
        this.kind = kind;
        this.action = action;
        if (kind == Kind.TILE) setTooltip(Tooltip.of(Text.literal(label)));
    }

    public BlockButton icon(int i) { this.icon = i; return this; }

    @Override
    public void onPress() { if (action != null) action.run(); }

    @Override
    public void playDownSound(SoundManager sm) { PkButton.playClick(sm); }

    @Override
    protected void renderWidget(DrawContext ctx, int mx, int my, float delta) {
        long now = System.currentTimeMillis();
        hover = Ease.approach(hover, (this.active && (isHovered() || isFocused())) ? 1f : 0f, now - last, 120f);
        last = now;
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        boolean down = isHovered() && net.minecraft.client.MinecraftClient.getInstance().mouse.wasLeftButtonClicked();
        int x = getX(), y = getY() - Math.round(hover) + (down ? 1 : 0), w = getWidth(), h = getHeight();
        int body = switch (kind) {
            case LAUNCH -> Colors.mix(0xFF141518, 0xFF202227, hover);
            case TILE -> Colors.mix(0xFF141518, 0xFF25282D, hover);
            case ACCENT -> Colors.mix(PkTheme.accent(), Colors.lighten(PkTheme.accent(), 18), hover);
        };
        if (!this.active) body = 0xFF1C1E22;
        int cut = kind == Kind.LAUNCH ? 5 : 2;
        // body with a cut bottom-right corner
        ctx.fill(x, y, x + w, y + h - cut, body);
        for (int i = 0; i < cut; i++) ctx.fill(x, y + h - cut + i, x + w - i - 1, y + h - cut + i + 1, body);
        // light top line, darker bottom edge (like the site's inset shadows)
        ctx.fill(x, y, x + w, y + 1, Colors.withAlpha(0xFFFFFFFF, 0.14f + 0.10f * hover));
        ctx.fill(x, y + h - 2 - (cut > 2 ? 0 : 0), x + w - cut - 1, y + h, Colors.withAlpha(0xFF000000, 0.35f));
        if (isFocused() && !isHovered()) PkDraw.outline(ctx, x - 1, y - 1, w + 2, h + 2, PkTheme.accent());

        int text = this.active ? (kind == Kind.ACCENT ? PkTheme.onAccent() : 0xFFF3F1EE) : 0xFF7E828A;
        switch (kind) {
            case LAUNCH -> {
                int sq = h - 8;
                ctx.fill(x + 4, y + 4, x + 4 + sq, y + 4 + sq, PkTheme.accent());
                ctx.fill(x + 4, y + 4 + sq - 2, x + 4 + sq, y + 4 + sq, Colors.withAlpha(0xFF000000, 0.25f));
                PkDraw.icon(ctx, Icons.PLAY, x + 4 + (sq - 9) / 2 + 1, y + 4 + (sq - 9) / 2, 9, 0xFFFFFFFF);
                String label = getMessage().getString();
                int scale = h >= 24 ? 2 : 1;
                int tx = x + 4 + sq + 8;
                int lw = PkFont.blockWidth(tr, label) * scale;
                if (tx + lw > x + w - 6) scale = 1;
                PkFont.drawBlockScaled(ctx, tr, label, tx, y + (h - 2 - 7 * scale) / 2, scale, text);
            }
            case TILE -> {
                if (h >= 30 && icon >= 0) {
                    String label = getMessage().getString();
                    if (label.equals("Resource Packs")) label = "Packs";
                    PkDraw.icon(ctx, icon, x + (w - 10) / 2, y + 6, 10, text);
                    int lw = PkFont.blockWidth(tr, label);
                    if (lw <= w - 4) PkFont.drawBlock(ctx, tr, label, x + (w - lw) / 2, y + h - 13, Colors.withAlpha(text, 0.8f));
                } else if (icon >= 0) PkDraw.icon(ctx, icon, x + (w - 10) / 2, y + (h - 2 - 10) / 2, 10, text);
            }
            case ACCENT -> {
                String label = getMessage().getString();
                int iw = icon >= 0 ? 13 : 0;
                int lw = PkFont.blockWidth(tr, label);
                int tx = x + (w - lw - iw) / 2;
                if (icon >= 0) PkDraw.icon(ctx, icon, tx, y + (h - 2 - 9) / 2, 9, text);
                PkFont.drawBlock(ctx, tr, label, tx + iw, y + (h - 2 - 7) / 2, text);
            }
        }
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder b) { appendDefaultNarrations(b); }
}
