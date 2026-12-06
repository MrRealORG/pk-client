package gg.pk.legacy.screen;

import gg.pk.legacy.PkLegacy;
import gg.pk.legacy.config.PkConfig;
import gg.pk.legacy.hud.Hud;
import gg.pk.legacy.render.Draw;
import gg.pk.legacy.util.Colors;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.input.Keyboard;

/**
 * HUD drag editor: drag widgets, scroll over one to resize it, right-click to hide it. Snaps to screen edges and the
 * centre lines (hold Alt to place freely). Hidden widgets are listed at the bottom; click one to show it again.
 */
public final class HudEditorScreen extends PkScreen {
    private String dragging;
    private int offX, offY;
    private float guideX = -1, guideY = -1;

    public HudEditorScreen(Screen parent) { super(parent); }

    @Override
    protected void drawBackdrop() {
        Draw.rect(0, 0, width, height, client.world == null ? Colors.BG : 0x40000000);
        // grid hint
        for (int x = 0; x < width; x += 20) Draw.rect(x, 0, x + 1, height, 0x08FFFFFF);
        for (int y = 0; y < height; y += 20) Draw.rect(0, y, width, y + 1, 0x08FFFFFF);
    }

    @Override
    protected void draw(int mx, int my, float delta) {
        if (dragging != null) drag(mx, my);
        if (guideX >= 0) Draw.rect(guideX, 0, guideX + 1, height, Colors.withAlpha(PkLegacy.accent() & 0xFFFFFF, 0xAA));
        if (guideY >= 0) Draw.rect(0, guideY, width, guideY + 1, Colors.withAlpha(PkLegacy.accent() & 0xFFFFFF, 0xAA));
        String hovered = null;
        for (String id : Hud.IDS) {
            PkConfig.Widget w = PkConfig.get().widget(id);
            if (!w.enabled) continue;
            int[] box = Hud.drawAt(id, w, width, height, true);
            boolean hover = in(mx, my, box[0], box[1], box[2], box[3]);
            if (hover && dragging == null) hovered = id;
            int edge = id.equals(dragging) || hover ? PkLegacy.accent() : 0x40FFFFFF;
            Draw.roundOutline(box[0] - 2, box[1] - 2, box[0] + box[2] + 2, box[1] + box[3] + 2, 3, edge);
        }
        // hidden widgets bar
        float x = 8, y = height - 22;
        Draw.text("Hidden:", x, y + 4, Colors.MUTED);
        x += Draw.width("Hidden:") + 6;
        for (String id : Hud.IDS) {
            if (PkConfig.get().widget(id).enabled) continue;
            String n = Hud.nameOf(id);
            float w = Draw.width(n) + 10;
            if (x + w > width - 70) break;
            button(n, x, y, w, 16, false);
            x += w + 4;
        }
        button("Done", width - 58, height - 22, 50, 16, true);
        String tip = hovered != null ? Hud.nameOf(hovered) + "  -  drag to move, scroll to resize, right-click to hide"
                : "Drag widgets. Hold Alt to place freely.";
        Draw.centered(tip, width / 2f, 8, Colors.TEXT);
    }

    private void drag(int mx, int my) {
        PkConfig.Widget w = PkConfig.get().widget(dragging);
        int[] size = Hud.SIZES.containsKey(dragging) ? Hud.SIZES.get(dragging) : new int[]{60, 14};
        float bw = size[0] * w.scale, bh = size[1] * w.scale;
        float nx = mx - offX, ny = my - offY;
        guideX = guideY = -1;
        if (!Keyboard.isKeyDown(Keyboard.KEY_LMENU) && !Keyboard.isKeyDown(Keyboard.KEY_RMENU)) {
            float snap = 5;
            if (Math.abs(nx) < snap) nx = 2;
            if (Math.abs(nx + bw - width) < snap) nx = width - bw - 2;
            if (Math.abs(nx + bw / 2f - width / 2f) < snap) { nx = width / 2f - bw / 2f; guideX = width / 2f; }
            if (Math.abs(ny) < snap) ny = 2;
            if (Math.abs(ny + bh - height) < snap) ny = height - bh - 2;
            if (Math.abs(ny + bh / 2f - height / 2f) < snap) { ny = height / 2f - bh / 2f; guideY = height / 2f; }
        }
        nx = Math.max(0, Math.min(width - bw, nx));
        ny = Math.max(0, Math.min(height - bh, ny));
        w.x = nx / width;
        w.y = ny / height;
    }

    private String widgetAt(int mx, int my) {
        for (int i = Hud.IDS.length - 1; i >= 0; i--) {
            String id = Hud.IDS[i];
            PkConfig.Widget w = PkConfig.get().widget(id);
            if (!w.enabled) continue;
            int[] size = Hud.SIZES.containsKey(id) ? Hud.SIZES.get(id) : new int[]{60, 14};
            float bw = size[0] * w.scale, bh = size[1] * w.scale;
            float x = Math.max(0, Math.min(width - bw, Math.round(w.x * width)));
            float y = Math.max(0, Math.min(height - bh, Math.round(w.y * height)));
            if (in(mx, my, x, y, bw, bh)) return id;
        }
        return null;
    }

    @Override
    protected void mouseClicked(int mx, int my, int button) {
        if (in(mx, my, width - 58, height - 22, 50, 16)) { close(); return; }
        float x = 8 + Draw.width("Hidden:") + 6, y = height - 22;
        for (String id : Hud.IDS) {
            if (PkConfig.get().widget(id).enabled) continue;
            float w = Draw.width(Hud.nameOf(id)) + 10;
            if (x + w > width - 70) break;
            if (in(mx, my, x, y, w, 16)) { PkConfig.get().widget(id).enabled = true; return; }
            x += w + 4;
        }
        String id = widgetAt(mx, my);
        if (id == null) return;
        if (button == 1) { PkConfig.get().widget(id).enabled = false; return; }
        PkConfig.Widget w = PkConfig.get().widget(id);
        dragging = id;
        offX = mx - Math.round(w.x * width);
        offY = my - Math.round(w.y * height);
    }

    @Override
    protected void mouseReleased(int mx, int my, int button) {
        dragging = null;
        guideX = guideY = -1;
    }

    @Override
    protected void scrolled(int dir) {
        String id = widgetAt(mouseX, mouseY);
        if (id == null) return;
        PkConfig.Widget w = PkConfig.get().widget(id);
        w.scale = Math.max(0.5f, Math.min(3f, Math.round((w.scale + dir * 0.1f) * 10) / 10f));
    }

    @Override
    protected void close() {
        PkLegacy.hudChanged();
        super.close();
    }
}
