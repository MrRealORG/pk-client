package gg.pk.client.screen;

import gg.pk.client.config.PkConfig;
import gg.pk.client.emotes.EmoteState;
import gg.pk.client.emotes.Emotes;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.Round;
import gg.pk.client.util.Colors;
import gg.pk.client.util.Ease;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;

/** Radial emote wheel: hold the emote key, point at an emote, release (or click). Esc closes. */
public class EmoteWheelScreen extends Screen {
    private final KeyBinding key;
    private final long openedAt = System.currentTimeMillis();
    private int hovered = -1;

    public EmoteWheelScreen(KeyBinding key) {
        super(Text.literal("Emotes"));
        this.key = key;
    }

    @Override
    public boolean shouldPause() { return false; }

    private int radius() { return Math.min(78, Math.min(width, height) / 2 - 30); }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float p = PkConfig.get().reduceMotion ? 1f : Ease.progress(openedAt, 160);
        ctx.fill(0, 0, width, height, Colors.withAlpha(0xFF000000, 0.35f * p));
        int cx = width / 2, cy = height / 2, r = Math.round(radius() * (0.85f + 0.15f * p));
        int n = Emotes.ALL.size();
        hovered = Emotes.slice(mouseX - cx, mouseY - cy, n, 22);
        for (int i = 0; i < n; i++) {
            double ang = i * Math.PI * 2 / n;
            int tx = cx + (int) Math.round(Math.sin(ang) * r), ty = cy - (int) Math.round(Math.cos(ang) * r);
            int w = 56, h = 24;
            boolean hot = i == hovered;
            Round.fill(ctx, tx - w / 2, ty - h / 2, w, h, 8, Colors.withAlpha(hot ? 0xFF25272D : 0xFF101116, 0.92f * p));
            Round.outline(ctx, tx - w / 2, ty - h / 2, w, h, 8, hot ? 0xFF7C83F7 : Colors.withAlpha(0xFFFFFFFF, 0.10f));
            String name = Emotes.ALL.get(i).name();
            PkFont.draw(ctx, textRenderer, name, tx - PkFont.width(textRenderer, name) / 2, ty - 4, hot ? 0xFFFFFFFF : 0xFFC9CAD2);
        }
        Round.fill(ctx, cx - 30, cy - 14, 60, 28, 14, Colors.withAlpha(0xFF101116, 0.92f * p));
        String mid = hovered >= 0 ? Emotes.ALL.get(hovered).name() : "Emotes";
        PkFont.draw(ctx, textRenderer, mid, cx - PkFont.width(textRenderer, mid) / 2, cy - 4, hovered >= 0 ? 0xFF7C83F7 : PkTheme.muted());
        String hint = PkConfig.get().emotes ? "Release or click to play \u00b7 move to stop" : "Emotes are off in the PK Menu";
        PkFont.draw(ctx, textRenderer, hint, cx - PkFont.width(textRenderer, hint) / 2, cy + r + 22, PkTheme.muted());
        super.render(ctx, mouseX, mouseY, delta);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {}

    private void pick() {
        int i = hovered;
        close();
        if (i < 0) return;
        String err = EmoteState.playSelf(Emotes.ALL.get(i).id());
        if (err != null && client != null && client.inGameHud != null) client.inGameHud.setOverlayMessage(Text.literal(err), false);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) { pick(); return true; }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (key != null && key.matchesKey(keyCode, scanCode)) { pick(); return true; }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    /** Mouse buttons bound to the emote key. */
    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (key != null && key.matchesMouse(button)) { pick(); return true; }
        return super.mouseReleased(mx, my, button);
    }

    static boolean unused(InputUtil.Key k) { return k == InputUtil.UNKNOWN_KEY; }
}
