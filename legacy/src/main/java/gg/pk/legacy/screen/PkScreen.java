package gg.pk.legacy.screen;

import gg.pk.legacy.PkLegacy;
import gg.pk.legacy.config.PkConfig;
import gg.pk.legacy.hud.Toasts;
import gg.pk.legacy.render.Draw;
import gg.pk.legacy.render.Effects;
import gg.pk.legacy.util.Anim;
import gg.pk.legacy.util.Colors;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * Base for every PK screen on 1.8.9: PK blur (or the cheap dim fallback) behind it, eased open, mouse wheel,
 * Esc goes back to the screen we came from, and small drawing helpers in the PK style.
 */
public abstract class PkScreen extends Screen {
    protected final Screen parent;
    protected long openedAt;
    protected int mouseX, mouseY;

    protected PkScreen(Screen parent) { this.parent = parent; }

    @Override
    public void init() {
        if (openedAt == 0) openedAt = System.currentTimeMillis();
        Keyboard.enableRepeatEvents(true);
    }

    @Override
    public void removed() {
        Keyboard.enableRepeatEvents(false);
        PkConfig.save();
    }

    /** 0→1 eased opening progress (≈180 ms; instant with Reduce motion). */
    protected float openProgress() {
        if (PkConfig.get().reduceMotion) return 1f;
        return Anim.easeOut((System.currentTimeMillis() - openedAt) / 180f);
    }

    @Override
    public boolean shouldPauseGame() { return false; }

    protected void drawBackdrop() {
        float p = openProgress();
        if (client.world == null) {
            Draw.rect(0, 0, width, height, Colors.BG);
            Draw.rect(0, 0, width, height, Colors.withAlpha(PkLegacy.accent() & 0xFFFFFF, 10));
        } else {
            int dim = Effects.blurActive() ? 0x55000000 : 0xB00B0C10;
            Draw.rect(0, 0, width, height, Colors.alpha(dim, p));
        }
    }

    @Override
    public void render(int mx, int my, float delta) {
        mouseX = mx;
        mouseY = my;
        drawBackdrop();
        draw(mx, my, delta);
        super.render(mx, my, delta);
        Toasts.render(width, height);
    }

    protected abstract void draw(int mx, int my, float delta);

    @Override
    public void handleMouse() {
        super.handleMouse();
        int d = Mouse.getEventDWheel();
        if (d != 0) scrolled(d > 0 ? 1 : -1);
    }

    protected void scrolled(int dir) {}

    @Override
    protected void keyPressed(char c, int key) {
        if (key == Keyboard.KEY_ESCAPE) { close(); return; }
    }

    protected void close() { client.setScreen(parent); }

    protected static boolean in(int mx, int my, float x, float y, float w, float h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    /** PK button: dark pill, hairline, accent when primary. Returns true when hovered. */
    protected boolean button(String label, float x, float y, float w, float h, boolean primary) {
        boolean hover = in(mouseX, mouseY, x, y, w, h);
        int fill = primary ? (hover ? Colors.mix(PkLegacy.accent(), 0xFFFFFFFF, 0.12f) : PkLegacy.accent())
                : (hover ? Colors.CARD_HOVER : Colors.CARD);
        Draw.card(x, y, x + w, y + h, 4, fill, primary ? 0x00000000 : 0x22FFFFFF);
        Draw.centered(label, x + w / 2f, y + (h - 8) / 2f, primary ? 0xFFFFFFFF : Colors.TEXT);
        return hover;
    }

    /** Animated switch (knob slides, track turns accent). {@code v} is 0..1. */
    protected static void knob(float x, float y, float v) {
        int track = Colors.mix(0xFF3A3C48, PkLegacy.accent(), v);
        Draw.round(x, y, x + 16, y + 9, 4.5f, track);
        float kx = x + 1 + v * 7;
        Draw.circle(kx + 3.5f, y + 4.5f, 3.5f, 0xFFFFFFFF);
    }

    protected void title(String t, String sub, float x, float y) {
        Draw.text(t, x, y, Colors.TEXT);
        if (sub != null) Draw.text(sub, x, y + 11, Colors.MUTED);
    }
}
