package gg.pk.client.screen;

import gg.pk.client.config.PkConfig;
import gg.pk.client.hud.HudElement;
import gg.pk.client.hud.HudLayout;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.PkFont;
import gg.pk.client.util.Colors;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Drag-and-drop HUD editor. Drag an item to move it (it snaps to the screen edges, the centre and other items;
 * hold Shift to place freely), scroll over it or drag its corner to resize, right-click to hide it. The Items
 * list turns any item on or off. Everything saves when you leave.
 */
public class HudEditorScreen extends Screen {
    private static final int SNAP = 4;
    private final Screen parent;
    private List<HudLayout.Placed> placed = new ArrayList<>();
    private HudLayout.Placed drag;          // item being moved or resized
    private boolean resizing;
    private float grabX, grabY;
    private Float guideX, guideY;           // snap guides while dragging
    private HudElement selected;
    private boolean itemsOpen;
    private int listX, listY, listW, listRowH = 16;

    public HudEditorScreen(Screen parent) {
        super(Text.literal("HUD editor"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        TextRenderer tr = textRenderer;
        // row 1: items, grid, reset, done   row 2: layout presets
        String grid = PkConfig.get().hudGrid ? "GRID ON" : "GRID OFF";
        String[] l1 = {"ITEMS", grid, "RESET", "DONE"};
        int[] w1 = new int[l1.length];
        int total = 0;
        for (int i = 0; i < l1.length; i++) { w1[i] = PkFont.blockWidth(tr, l1[i]) + 16; total += w1[i] + 4; }
        int x = (width - total + 4) / 2, y = height / 2 + 6;
        Runnable[] act = {
                () -> itemsOpen = !itemsOpen,
                () -> { PkConfig.get().hudGrid = !PkConfig.get().hudGrid; PkConfig.save(); clearAndInit(); },
                () -> { HudLayout.reset(); PkConfig.get().hudPreset = ""; PkConfig.save(); selected = null; },
                this::close};
        for (int i = 0; i < l1.length; i++) {
            addDrawableChild(new gg.pk.client.ui.PixelButton(x, y, w1[i], 18, l1[i], i == 3, act[i]));
            x += w1[i] + 4;
        }
        var presets = gg.pk.client.hud.HudPresets.ALL;
        int pw = 0;
        for (var p : presets) pw += PkFont.blockWidth(tr, p.title().toUpperCase(java.util.Locale.ROOT)) + 16 + 4;
        x = (width - pw + 4) / 2;
        int y2 = y + 24;
        for (var p : presets) {
            String t = p.title().toUpperCase(java.util.Locale.ROOT);
            int bw = PkFont.blockWidth(tr, t) + 16;
            boolean cur = p.id().equals(PkConfig.get().hudPreset);
            addDrawableChild(new gg.pk.client.ui.PixelButton(x, y2, bw, 18, t, cur, () -> {
                gg.pk.client.hud.HudPresets.apply(p);
                PkConfig.save();
                gg.pk.client.hud.PkHud.markDirty();
                selected = null;
                clearAndInit();
            }));
            x += bw + 4;
        }
        listW = 150;
        listX = (width - listW) / 2;
        listY = y2 + 24;
    }

    private void refresh() {
        if (client == null) { placed = List.of(); return; }
        List<HudLayout.Placed> now = HudLayout.place(client, width, height, true);
        if (drag != null) {
            List<HudLayout.Placed> merged = new ArrayList<>();
            for (HudLayout.Placed p : now) merged.add(p.e() == drag.e() ? drag : p);
            now = merged;
        }
        placed = now;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, client != null && client.world != null ? 0x55000000 : 0xFF121316);
        // grid (when snapping to it) and a faint centre cross so items can be lined up by eye
        if (PkConfig.get().hudGrid) {
            int g = PkConfig.get().hudGridSize * 4, dot = 0x22FFFFFF;
            for (int gx = 0; gx < width; gx += g) for (int gy = 0; gy < height; gy += g) ctx.fill(gx, gy, gx + 1, gy + 1, dot);
        }
        int line = Colors.withAlpha(0xFFF3F1EE, 0.08f);
        ctx.fill(width / 2, 0, width / 2 + 1, height, line);
        ctx.fill(0, height / 2, width, height / 2 + 1, line);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        refresh();
        TextRenderer tr = textRenderer;
        renderBackground(ctx, mouseX, mouseY, delta);
        // title card in the middle
        String title = "HUD EDITOR";
        String hint = "Drag to move \u00b7 Scroll or drag the corner to resize \u00b7 Shift = no snap \u00b7 Right-click hides";
        int tw = PkFont.blockWidth(tr, title) * 2, hw = PkFont.width(tr, hint);
        int cw = Math.max(hw, 260) + 24, cy = height / 2 - 40;
        gg.pk.client.ui.Pixel.panel(ctx, (width - cw) / 2, cy, cw, 92, gg.pk.client.ui.Pixel.PANEL);
        gg.pk.client.ui.Pixel.rect(ctx, (width - cw) / 2 + 2, cy, cw - 4, 2, PkTheme.accent());
        gg.pk.client.ui.Pixel.heading(ctx, tr, title, (width - tw) / 2, cy + 8, 2, 0xFFFFFFFF);
        PkFont.draw(ctx, tr, hint, (width - hw) / 2, cy + 30, 0xFF8E8F9D);
        if (client.player == null) {
            String nw = "Join a world to see your real HUD here.";
            PkFont.draw(ctx, tr, nw, (width - PkFont.width(tr, nw)) / 2, cy - 14, 0xFFF5C02E);
        }
        for (var d : this.children()) if (d instanceof net.minecraft.client.gui.Drawable dr) dr.render(ctx, mouseX, mouseY, delta);


        // items
        HudLayout.Placed hover = drag != null ? drag : itemAt(mouseX, mouseY);
        for (HudLayout.Placed p : placed) {
            HudLayout.draw(ctx, client, p, true);
            boolean hot = p == hover || p.e() == selected;
            int col = hot ? PkTheme.accent() : Colors.withAlpha(0xFFF3F1EE, 0.35f);
            gg.pk.client.ui.Pixel.frame(ctx, (int) p.x() - 1, (int) p.y() - 1, (int) Math.ceil(p.sw()) + 2, (int) Math.ceil(p.sh()) + 2, col);
            if (hot) {
                ctx.fill((int) p.right() - 3, (int) p.bottom() - 3, (int) p.right() + 2, (int) p.bottom() + 2, PkTheme.accent());
                String tag = p.e().title + "  " + Math.round(p.s() / HudLayout.globalScale() * 100) + "%";
                int tagW = PkFont.width(tr, tag) + 8;
                float ty = p.y() - 13 >= 0 ? p.y() - 13 : p.bottom() + 3;
                float tx = Math.min(Math.max(0, p.x()), width - tagW);
                gg.pk.client.ui.Pixel.rect(ctx, (int) tx, (int) ty, tagW, 11, PkTheme.accent());
                PkFont.draw(ctx, tr, tag, (int) tx + 4, (int) ty + 2, 0xFFFFFFFF);
            }
        }
        if (guideX != null) ctx.fill(Math.round(guideX), 0, Math.round(guideX) + 1, height, Colors.withAlpha(PkTheme.accent(), 0.8f));
        if (guideY != null) ctx.fill(0, Math.round(guideY), width, Math.round(guideY) + 1, Colors.withAlpha(PkTheme.accent(), 0.8f));

        if (itemsOpen) renderItems(ctx, tr, mouseX, mouseY);
    }

    private void renderItems(DrawContext ctx, TextRenderer tr, int mx, int my) {
        HudElement[] all = HudElement.values();
        int h = all.length * listRowH + 8;
        int y = Math.min(listY, height - h - 4);
        listY = Math.max(4, y);
        gg.pk.client.ui.Pixel.panel(ctx, listX, listY, listW, h, gg.pk.client.ui.Pixel.PANEL);
        for (int i = 0; i < all.length; i++) {
            HudElement e = all[i];
            int ry = listY + 4 + i * listRowH;
            boolean hot = mx >= listX && mx < listX + listW && my >= ry && my < ry + listRowH;
            if (hot) gg.pk.client.ui.Pixel.rect(ctx, listX + 3, ry, listW - 6, listRowH, 0xFF25272D);
            PkFont.draw(ctx, tr, e.title, listX + 10, ry + 4, 0xFFF3F1EE);
            // switch
            int sx = listX + listW - 30, sy = ry + 3;
            boolean on = e.enabled();
            gg.pk.client.ui.Pixel.toggle(ctx, sx, sy, on, on ? 1f : 0f);
        }
    }

    private HudLayout.Placed itemAt(double mx, double my) {
        for (int i = placed.size() - 1; i >= 0; i--) if (placed.get(i).contains(mx, my)) return placed.get(i);
        return null;
    }

    private boolean inCorner(HudLayout.Placed p, double mx, double my) {
        return mx >= p.right() - 5 && mx <= p.right() + 3 && my >= p.bottom() - 5 && my <= p.bottom() + 3;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (itemsOpen) {
            HudElement[] all = HudElement.values();
            int h = all.length * listRowH + 8;
            if (mx >= listX && mx < listX + listW && my >= listY && my < listY + h) {
                int i = (int) ((my - listY - 4) / listRowH);
                if (i >= 0 && i < all.length) { all[i].setEnabled(!all[i].enabled()); PkConfig.save(); }
                return true;
            }
        }
        if (super.mouseClicked(mx, my, button)) return true;
        refresh();
        HudLayout.Placed p = null;
        for (int i = placed.size() - 1; i >= 0; i--) {
            HudLayout.Placed c = placed.get(i);
            if (c.contains(mx, my) || inCorner(c, mx, my)) { p = c; break; }
        }
        if (p == null) { selected = null; itemsOpen = false; return false; }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            p.e().setEnabled(false);
            PkConfig.save();
            selected = null;
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        freeze();
        selected = p.e();
        drag = p;
        resizing = inCorner(p, mx, my);
        grabX = (float) (mx - p.x());
        grabY = (float) (my - p.y());
        return true;
    }

    /** The first time anything moves, pin every item where it is, so the default stack doesn't reshuffle. */
    private void freeze() {
        var saved = PkConfig.get().hudLayout;
        for (HudLayout.Placed q : placed) if (!saved.containsKey(q.e().id)) HudLayout.save(q, width, height);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (drag == null) return super.mouseDragged(mx, my, button, dx, dy);
        if (resizing) {
            float want = (float) Math.max(8, mx - drag.x()) / drag.w();
            float g = HudLayout.globalScale();
            float own = HudLayout.clampScale(Math.round(want / g * 10f) / 10f);
            drag = drag.scaled(own * g);
            return true;
        }
        float nx = (float) (mx - grabX), ny = (float) (my - grabY);
        guideX = guideY = null;
        if (!hasShiftDown()) {
            List<float[]> others = new ArrayList<>();
            for (HudLayout.Placed o : placed) if (o.e() != drag.e()) others.add(gg.pk.client.hud.HudSnap.box(o.x(), o.y(), o.sw(), o.sh()));
            int grid = PkConfig.get().hudGrid ? PkConfig.get().hudGridSize : 0;
            var r = gg.pk.client.hud.HudSnap.snap(nx, ny, drag.sw(), drag.sh(), width, height, others, grid, SNAP, HudLayout.MARGIN, HudLayout.GAP);
            nx = r.x();
            ny = r.y();
            if (!Float.isNaN(r.guideX())) guideX = r.guideX();
            if (!Float.isNaN(r.guideY())) guideY = r.guideY();
        }
        nx = Math.max(0, Math.min(width - drag.sw(), nx));
        ny = Math.max(0, Math.min(height - drag.sh(), ny));
        drag = drag.at(nx, ny);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (drag != null) {
            HudLayout.save(drag, width, height);
            PkConfig.save();
            drag = null;
            resizing = false;
            guideX = guideY = null;
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        refresh();
        HudLayout.Placed p = itemAt(mx, my);
        if (p == null || v == 0) return super.mouseScrolled(mx, my, h, v);
        freeze();
        float g = HudLayout.globalScale();
        float own = gg.pk.client.hud.HudSnap.stepScale(p.s() / g, v > 0 ? 1 : -1, HudLayout.MIN_SCALE, HudLayout.MAX_SCALE);
        // grow around the box's centre
        float cx = p.x() + p.sw() / 2f, cy = p.y() + p.sh() / 2f;
        HudLayout.Placed q = p.scaled(own * g);
        q = q.at(Math.max(0, Math.min(width - q.sw(), cx - q.sw() / 2f)), Math.max(0, Math.min(height - q.sh(), cy - q.sh() / 2f)));
        HudLayout.save(q, width, height);
        PkConfig.save();
        selected = p.e();
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (selected != null && (keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE)) {
            selected.setEnabled(false);
            PkConfig.save();
            selected = null;
            return true;
        }
        if (selected != null && keyCode >= GLFW.GLFW_KEY_RIGHT && keyCode <= GLFW.GLFW_KEY_UP) {
            refresh();
            for (HudLayout.Placed p : placed) {
                if (p.e() != selected) continue;
                freeze();
                int step = hasShiftDown() ? 10 : 1;
                float nx = p.x(), ny = p.y();
                switch (keyCode) {
                    case GLFW.GLFW_KEY_LEFT -> nx -= step;
                    case GLFW.GLFW_KEY_RIGHT -> nx += step;
                    case GLFW.GLFW_KEY_UP -> ny -= step;
                    case GLFW.GLFW_KEY_DOWN -> ny += step;
                    default -> {}
                }
                nx = Math.max(0, Math.min(width - p.sw(), nx));
                ny = Math.max(0, Math.min(height - p.sh(), ny));
                HudLayout.save(p.at(nx, ny), width, height);
                PkConfig.save();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void close() {
        PkConfig.save();
        gg.pk.client.hud.PkHud.markDirty();
        if (client != null) client.setScreen(parent);
    }
}
