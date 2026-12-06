package gg.pk.client.ui;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.text.Text;

/** PK Pixel button widget (bevel + hard shadow, Blockletter label, 1-px press dip). Optional 16-px PK icon. */
public class PixelButton extends PressableWidget {
    private final Runnable action;
    private final boolean primary;
    private int icon = -1;
    private final String label;

    public PixelButton(int x, int y, int w, int h, String label, boolean primary, Runnable action) {
        super(x, y, w, h, Text.literal(label));
        this.label = label;
        this.primary = primary;
        this.action = action;
    }

    public PixelButton icon(int pkIcon) { this.icon = pkIcon; return this; }

    @Override
    public void onPress() { action.run(); }

    @Override
    public void playDownSound(SoundManager sm) { PkButton.playClick(sm); }

    @Override
    protected void renderWidget(DrawContext ctx, int mx, int my, float delta) {
        var tr = net.minecraft.client.MinecraftClient.getInstance().textRenderer;
        boolean hover = active && (isHovered() || isFocused());
        boolean pressed = hover && isHovered() && org.lwjgl.glfw.GLFW.glfwGetMouseButton(
                net.minecraft.client.MinecraftClient.getInstance().getWindow().getHandle(), 0) == 1;
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        if (icon < 0) {
            Pixel.button(ctx, tr, x, y, w, h, label, primary, hover, pressed, active);
            return;
        }
        Pixel.button(ctx, tr, x, y, w, h, "", primary, hover, pressed, active);
        int dy = pressed ? 1 : 0;
        int lw = PkFont.blockWidth(tr, label);
        int total = 16 + (label.isEmpty() ? 0 : 4 + lw);
        int ix = x + (w - total) / 2, iy = y + dy + (h - 2 - 16) / 2;
        Pixel.icon16(ctx, icon, ix, iy, 16, active ? 0xFFFFFFFF : 0xFF8E8F9D);
        if (!label.isEmpty()) PkFont.drawBlock(ctx, tr, label, ix + 20, y + dy + (h - 2 - 7) / 2,
                primary ? 0xFFFFFFFF : active ? 0xFFFFFFFF : Pixel.MUTED);
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder b) { appendDefaultNarrations(b); }
}
