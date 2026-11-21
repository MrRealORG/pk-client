package gg.pk.client.screen;

import gg.pk.client.config.PkConfig;
import gg.pk.client.hud.HudElement;
import gg.pk.client.hud.HudLayout;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.Round;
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
        int bw1 = PkFont.width(tr, "Items") + 18, bw2 = PkFont.width(tr, "Reset") + 18, bw3 = PkFont.width(tr, "Done") + 22;
        int total = bw1 + bw2 + bw3 + 8;
        int x = (width - total) / 2, y = height / 2 + 12;
        addDrawableChild(new PkButton(x, y, bw1, 18, "Items", PkButton.Style.SECONDARY, () -> itemsOpen = !itemsOpen));
        addDrawableChild(new PkButton(x + bw1 + 4, y, bw2, 18, "Reset", PkButton.Style.SECONDARY, () -> { HudLayout.reset(); PkConfig.save(); selected = null; }));
        addDrawableChild(new PkButton(x + bw1 + bw2 + 8, y, bw3, 18, "Done", PkButton.Style.PRIMARY, this::close));
        listW = 150;
        listX = (width - listW) / 2;
        listY = y + 24;
    }

    private void refresh() {
        if (client == null || client.player == null) { placed = List.of(); return; }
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
        ctx.fill(0, 0, width, height, 0x55000000);
        // faint centre cross so items can be lined up by eye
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
        String title = "HUD editor";
        String hint = "Drag to move \u00b7 Scroll to resize \u00b7 Right-click to hide";
        int tw = PkFont.boldWidth(tr, title), hw = PkFont.width(tr, hint);
        int cw = Math.max(hw, 150) + 24, cy = height / 2 - 30;
        Round.fill(ctx, (width - cw) / 2f, cy, cw, 70, 8, 0xEE141518);
        Round.outline(ctx, (width - cw) / 2f, cy, cw, 70, 8, 0xFF2E3137);
        PkFont.drawBold(ctx, tr, title, (width - tw) / 2, cy + 8, 0xFFF3F1EE);
        PkFont.draw(ctx, tr, hint, (width - hw) / 2, cy + 22, 0xFFA3A6AD);
        for (var d : this.children()) if (d instanceof net.minecraft.client.gui.Drawable dr) dr.render(ctx, mouseX, mouseY, delta);


        // items
        HudLayout.Placed hover = drag != null ? drag : itemAt(mouseX, mouseY);
        for (HudLayout.Placed p : placed) {
            HudLayout.draw(ctx, client, p, true);
            boolean hot = p == hover || p.e() == selected;
            int col = hot ? PkTheme.accent() : Colors.withAlpha(0xFFF3F1EE, 0.35f);
            Round.outline(ctx, p.x() - 1, p.y() - 1, p.sw() + 2, p.sh() + 2, 3, col);
            if (hot) {
                ctx.fill((int) p.right() - 3, (int) p.bottom() - 3, (int) p.right() + 2, (int) p.bottom() + 2, PkTheme.accent());
                String tag = p.e().title + "  " + Math.round(p.s() / HudLayout.globalScale() * 100) + "%";
                int tagW = PkFont.width(tr, tag) + 8;
                float ty = p.y() - 13 >= 0 ? p.y() - 13 : p.bottom() + 3;
                float tx = Math.min(Math.max(0, p.x()), width - tagW);
                Round.fill(ctx, tx, ty, tagW, 11, 2, PkTheme.accent());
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
        Round.fill(ctx, listX, listY, listW, h, 6, 0xF0141518);
        Round.outline(ctx, listX, listY, listW, h, 6, 0xFF2E3137);
        for (int i = 0; i < all.length; i++) {
            HudElement e = all[i];
            int ry = listY + 4 + i * listRowH;
            boolean hot = mx >= listX && mx < listX + listW && my >= ry && my < ry + listRowH;
            if (hot) Round.fill(ctx, listX + 3, ry, listW - 6, listRowH, 3, 0xFF25282D);
            PkFont.draw(ctx, tr, e.title, listX + 10, ry + 4, 0xFFF3F1EE);
            // switch
            int sx = listX + listW - 30, sy = ry + 3;
            boolean on = e.enabled();
            Round.fill(ctx, sx, sy, 20, 10, 5, on ? PkTheme.accent() : 0xFF3A3D44);
            Round.fill(ctx, on ? sx + 11 : sx + 1, sy + 1, 8, 8, 4, 0xFFF3F1EE);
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
            float own = HudLayout.clampScale(Math.round(want / g * 20f) / 20f);
            drag = drag.scaled(own * g);
            return true;
        }
        float nx = (float) (mx - grabX), ny = (float) (my - grabY);
        guideX = guideY = null;
        if (!hasShiftDown()) {
            float[] sx = snap(nx, drag.sw(), width, true);
            float[] sy = snap(ny, drag.sh(), height, false);
            nx = sx[0];
            ny = sy[0];
            if (!Float.isNaN(sx[1])) guideX = sx[1];
            if (!Float.isNaN(sy[1])) guideY = sy[1];
        }
        nx = Math.max(0, Math.min(width - drag.sw(), nx));
        ny = Math.max(0, Math.min(height - drag.sh(), ny));
        drag = drag.at(nx, ny);
        return true;
    }

    /** Returns {snapped position, guide line or NaN}. */
    private float[] snap(float pos, float size, int screen, boolean xAxis) {
        List<float[]> targets = new ArrayList<>();   // {position, guide}
        targets.add(new float[]{HudLayout.MARGIN, HudLayout.MARGIN});
        targets.add(new float[]{screen - HudLayout.MARGIN - size, screen - HudLayout.MARGIN});
        targets.add(new float[]{(screen - size) / 2f, screen / 2f});
        for (HudLayout.Placed o : placed) {
            if (o.e() == drag.e()) continue;
            float a = xAxis ? o.x() : o.y(), b = xAxis ? o.right() : o.bottom();
            targets.add(new float[]{a, a});                               // same start
            targets.add(new float[]{b - size, b});                        // same end
            targets.add(new float[]{b + HudLayout.GAP, b});               // right after
            targets.add(new float[]{a - size - HudLayout.GAP, a});        // right before
        }
        float best = Float.NaN, guide = Float.NaN, dist = SNAP + 0.001f;
        for (float[] t : targets) {
            float d = Math.abs(t[0] - pos);
            if (d < dist) { dist = d; best = t[0]; guide = t[1]; }
        }
        return Float.isNaN(best) ? new float[]{pos, Float.NaN} : new float[]{best, guide};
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
        float own = HudLayout.clampScale(Math.round((p.s() / g + (v > 0 ? 0.05f : -0.05f)) * 20f) / 20f);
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
        if (client != null) client.setScreen(parent);
    }
}
