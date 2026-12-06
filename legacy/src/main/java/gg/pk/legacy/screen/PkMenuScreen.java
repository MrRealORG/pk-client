package gg.pk.legacy.screen;

import com.mojang.blaze3d.platform.GlStateManager;
import gg.pk.legacy.PkLegacy;
import gg.pk.legacy.bridge.PkBridge;
import gg.pk.legacy.bridge.Protocol;
import gg.pk.legacy.config.PkConfig;
import gg.pk.legacy.module.ModuleCatalog;
import gg.pk.legacy.module.Modules;
import gg.pk.legacy.render.Draw;
import gg.pk.legacy.util.Anim;
import gg.pk.legacy.util.Colors;
import net.minecraft.client.gui.screen.Screen;
import org.lwjgl.input.Keyboard;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The PK Menu on 1.8.9 (Right Shift): categories on the left, a search box, and a grid of module tiles with an icon,
 * name and an animated switch. Click a tile to toggle, click its gear (or right-click) for settings, Shift-click to
 * favourite. Smooth: eased open, smooth scrolling, hover lift, knob slide, grid slide-in when the list changes.
 * Keyboard: arrows move, Enter toggles, Tab changes category, typing searches.
 */
public final class PkMenuScreen extends PkScreen {
    private static Modules.Category lastCategory = Modules.Category.ALL;

    private Modules.Category category = lastCategory;
    private String query = "";
    private List<Modules.Module> shown;
    private Modules.Module open;           // settings page, or null for the grid
    private final SettingsPanel panel = new SettingsPanel();
    private float scroll, scrollTarget;
    private long listChangedAt;
    private int selected = -1;
    private final Map<String, Float> hoverAnim = new HashMap<String, Float>();
    private final Map<String, Float> knobAnim = new HashMap<String, Float>();
    private long lastFrame;

    // layout (computed in draw)
    private float px, py, pw, ph, gx, gy, gw, gh;
    private int cols;
    private static final int TILE_W = 78, TILE_H = 64, GAP = 6;

    public PkMenuScreen(Screen parent) {
        super(parent);
        panel.onChange(new Runnable() { @Override public void run() { if (open != null) PkLegacy.moduleChanged(open); } });
    }

    @Override
    public void init() {
        super.init();
        refresh();
    }

    private void refresh() {
        shown = Modules.favouritesFirst(PkLegacy.MODULES.search(category, query), PkConfig.get().favourites);
        listChangedAt = System.currentTimeMillis();
        scrollTarget = 0;
        if (selected >= shown.size()) selected = shown.isEmpty() ? -1 : shown.size() - 1;
    }

    @Override
    protected void draw(int mx, int my, float delta) {
        long now = System.currentTimeMillis();
        float dt = lastFrame == 0 ? 0.016f : Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        float p = openProgress();
        pw = Math.min(width - 16, 440);
        ph = Math.min(height - 16, 270);
        px = (width - pw) / 2f;
        py = (height - ph) / 2f + (1 - p) * 8;

        GlStateManager.pushMatrix();
        float s = 0.96f + 0.04f * p;
        GlStateManager.translate(width / 2f, height / 2f, 0);
        GlStateManager.scale(s, s, 1);
        GlStateManager.translate(-width / 2f, -height / 2f, 0);

        int a = Math.round(p * 255);
        Draw.card(px, py, px + pw, py + ph, 8, Colors.withAlpha(0x12131A, Math.round(a * 0.96f)), Colors.withAlpha(0xFFFFFF, Math.round(a * 0.12f)));

        // sidebar
        float sx = px + 8, sy = py + 10;
        Draw.icon("pk", sx, sy - 2, 14, Colors.alpha(PkLegacy.accent(), p));
        Draw.text("PK Client", sx + 18, sy + 1, Colors.alpha(Colors.TEXT, p));
        float cy = sy + 22;
        for (Modules.Category c : Modules.Category.values()) {
            boolean sel = c == category && open == null;
            boolean hover = in(mx, my, sx - 2, cy - 3, 92, 16);
            if (sel) Draw.round(sx - 2, cy - 3, sx + 90, cy + 13, 4, Colors.withAlpha(PkLegacy.accent() & 0xFFFFFF, 0x38));
            else if (hover) Draw.round(sx - 2, cy - 3, sx + 90, cy + 13, 4, 0x14FFFFFF);
            Draw.icon(c.icon, sx + 2, cy - 1, 10, sel ? PkLegacy.accent() : Colors.MUTED);
            Draw.text(c.title, sx + 16, cy + 1, sel ? Colors.TEXT : Colors.MUTED);
            String n = String.valueOf(PkLegacy.MODULES.count(c));
            Draw.text(n, sx + 86 - Draw.width(n), cy + 1, Colors.DIM);
            cy += 17;
        }
        // launcher status chip
        PkBridge b = PkLegacy.bridge();
        boolean conn = b != null && b.isConnected();
        String chip = conn ? "Launcher connected" : (b != null && b.launchedByPk() ? "Launcher offline" : "Not started by PK");
        float chipY = py + ph - 22;
        Draw.round(sx - 2, chipY, sx + 90, chipY + 14, 7, 0x14FFFFFF);
        Draw.circle(sx + 6, chipY + 7, 2.5f, conn ? Colors.GOOD : 0xFF6B6E7C);
        GlStateManager.pushMatrix();
        GlStateManager.translate(sx + 12, chipY + 4.5f, 0);
        GlStateManager.scale(0.75f, 0.75f, 1);
        Draw.text(chip, 0, 0, Colors.MUTED);
        GlStateManager.popMatrix();
        Protocol.PkProfile prof = PkLegacy.pkProfile();
        if (prof.signedIn) {
            Draw.text(Protocol.limit(prof.pkUsername, 14), sx, chipY - 12, Colors.TEXT);
        }

        // header: title + search + edit hud
        float hx = px + 108, hy = py + 8;
        Draw.rect(px + 102, py + 8, px + 103, py + ph - 8, 0x14FFFFFF);
        if (open == null) {
            String t = query.isEmpty() ? category.title : "Search";
            Draw.text(t, hx, hy + 4, Colors.TEXT);
            Draw.text(shown.size() + (shown.size() == 1 ? " module" : " modules"), hx + Draw.width(t) + 6, hy + 4, Colors.DIM);
        } else {
            boolean hb = in(mx, my, hx - 2, hy, 14, 16);
            Draw.text("<", hx, hy + 4, hb ? Colors.TEXT : Colors.MUTED);
            Draw.text(open.name, hx + 12, hy + 4, Colors.TEXT);
        }
        float searchW = 120, searchX = px + pw - 8 - searchW - 58;
        Draw.card(searchX, hy, searchX + searchW, hy + 16, 4, Colors.CARD, query.isEmpty() ? 0x14FFFFFF : Colors.withAlpha(PkLegacy.accent() & 0xFFFFFF, 0x99));
        Draw.icon("search", searchX + 4, hy + 4, 8, Colors.DIM);
        String qText = query.isEmpty() ? "Search modules" : query + ((now / 500) % 2 == 0 ? "_" : "");
        Draw.text(Draw.font().trimToWidth(qText, (int) searchW - 18, true), searchX + 15, hy + 4, query.isEmpty() ? Colors.DIM : Colors.TEXT);
        button("Edit HUD", px + pw - 8 - 54, hy, 54, 16, false);

        // content
        gx = hx;
        gy = py + 32;
        gw = px + pw - 8 - gx;
        gh = py + ph - 8 - gy;
        scroll = Anim.approach(scroll, scrollTarget, 16f, dt);
        Draw.scissor((int) gx - 2, (int) gy - 2, (int) gw + 4, (int) gh + 4);
        if (open != null) {
            Draw.text(open.about, gx, gy - scroll, Colors.MUTED);
            float yy = gy + 14 - scroll;
            if (open.serverNote != null) { Draw.text(open.serverNote, gx, yy, 0xFFFFC857); yy += 12; }
            if (!ModuleCatalog.isSettingsOnly(open)) {
                boolean hover = in(mx, my, gx, yy, gw, 19);
                Draw.card(gx, yy, gx + gw, yy + 19, 4, hover ? Colors.CARD_HOVER : Colors.CARD, 0x14FFFFFF);
                Draw.text(open.on() ? "Enabled" : "Disabled", gx + 8, yy + 6, Colors.TEXT);
                Float kv = knobAnim.get(open.id);
                float kcur = Anim.approach(kv == null ? (open.on() ? 1 : 0) : kv, open.on() ? 1 : 0, 18f, dt);
                knobAnim.put(open.id, kcur);
                knob(gx + gw - 24, yy + 5, kcur);
                yy += SettingsPanel.ROW;
            }
            panel.render(open.settings, gx, yy, gw, mx, my);
        } else {
            drawGrid(mx, my, dt);
        }
        Draw.noScissor();
        GlStateManager.popMatrix();
    }

    private void drawGrid(int mx, int my, float dt) {
        cols = Math.max(1, (int) ((gw + GAP) / (TILE_W + GAP)));
        float tileW = (gw - GAP * (cols - 1)) / cols;
        float slide = Anim.easeOut((System.currentTimeMillis() - listChangedAt) / 200f);
        if (PkConfig.get().reduceMotion) slide = 1;
        if (shown.isEmpty()) {
            Draw.centered("No modules match \"" + query + "\"", gx + gw / 2f, gy + 30, Colors.MUTED);
            return;
        }
        for (int i = 0; i < shown.size(); i++) {
            Modules.Module m = shown.get(i);
            int col = i % cols, row = i / cols;
            float x = gx + col * (tileW + GAP);
            float y = gy + row * (TILE_H + GAP) - scroll + (1 - slide) * (6 + row * 3);
            if (y > gy + gh || y + TILE_H < gy) continue;
            boolean hover = in(mx, my, x, y, tileW, TILE_H) && my >= gy && my < gy + gh;
            Float h = hoverAnim.get(m.id);
            float hv = Anim.approach(h == null ? 0 : h, hover || i == selected ? 1 : 0, 20f, dt);
            hoverAnim.put(m.id, hv);
            boolean on = m.on();
            boolean settingsOnly = ModuleCatalog.isSettingsOnly(m);
            float lift = hv * 1.5f;
            int fill = Colors.mix(Colors.CARD, Colors.CARD_HOVER, hv);
            int edge = on && !settingsOnly ? Colors.withAlpha(PkLegacy.accent() & 0xFFFFFF, 0x88) : Colors.withAlpha(0xFFFFFF, Math.round(0x14 + hv * 0x20));
            Draw.card(x, y - lift, x + tileW, y + TILE_H - lift, 6, Colors.alpha(fill, slide), Colors.alpha(edge, slide));
            int iconCol = on && !settingsOnly ? PkLegacy.accent() : 0xFFB9BCC8;
            Draw.icon(m.icon, x + tileW / 2f - 10, y + 8 - lift, 20, Colors.alpha(iconCol, slide));
            String name = Draw.font().trimToWidth(m.name, (int) tileW - 8);
            Draw.centered(name, x + tileW / 2f, y + 33 - lift, Colors.alpha(Colors.TEXT, slide));
            if (settingsOnly) {
                Draw.centered("Settings", x + tileW / 2f, y + 47 - lift, Colors.alpha(Colors.DIM, slide));
            } else {
                Float kv = knobAnim.get(m.id);
                float kcur = Anim.approach(kv == null ? (on ? 1 : 0) : kv, on ? 1 : 0, 18f, dt);
                knobAnim.put(m.id, kcur);
                knob(x + tileW / 2f - 8, y + 47 - lift, kcur);
            }
            if (m.hasSettings()) Draw.icon("gear", x + tileW - 13, y + 4 - lift, 9, hover ? Colors.TEXT : Colors.DIM);
            if (PkConfig.get().favourites.contains(m.id)) Draw.icon("star", x + 4, y + 4 - lift, 8, 0xFFFFC857);
        }
    }

    private float contentHeight() {
        if (open != null) return 40 + panel.height(open.settings) + SettingsPanel.ROW;
        int rows = (shown.size() + Math.max(1, cols) - 1) / Math.max(1, cols);
        return rows * (TILE_H + GAP);
    }

    @Override
    protected void scrolled(int dir) {
        float max = Math.max(0, contentHeight() - gh);
        scrollTarget = Math.max(0, Math.min(max, scrollTarget - dir * 30));
    }

    @Override
    protected void mouseClicked(int mx, int my, int button) {
        // sidebar categories
        float sx = px + 8, cy = py + 10 + 22;
        for (Modules.Category c : Modules.Category.values()) {
            if (in(mx, my, sx - 2, cy - 3, 92, 16)) {
                category = lastCategory = c;
                open = null;
                selected = -1;
                refresh();
                return;
            }
            cy += 17;
        }
        float hx = px + 108, hy = py + 8;
        if (in(mx, my, px + pw - 8 - 54, hy, 54, 16)) { client.setScreen(new HudEditorScreen(this)); return; }
        if (open != null) {
            if (in(mx, my, hx - 2, hy, 80, 16)) { open = null; scrollTarget = 0; return; }
            float yy = gy + 14 - scroll + (open.serverNote != null ? 12 : 0);
            if (!ModuleCatalog.isSettingsOnly(open)) {
                if (in(mx, my, gx, yy, gw, 19)) { open.toggle(); PkLegacy.moduleChanged(open); return; }
                yy += SettingsPanel.ROW;
            }
            panel.click(open.settings, gx, yy, gw, mx, my, button);
            return;
        }
        if (my < gy || my > gy + gh) return;
        float tileW = (gw - GAP * (cols - 1)) / cols;
        for (int i = 0; i < shown.size(); i++) {
            int col = i % cols, row = i / cols;
            float x = gx + col * (tileW + GAP), y = gy + row * (TILE_H + GAP) - scroll;
            if (!in(mx, my, x, y, tileW, TILE_H)) continue;
            Modules.Module m = shown.get(i);
            selected = i;
            if (hasShiftDown()) { Modules.toggleFavourite(PkConfig.get().favourites, m.id); PkConfig.save(); return; }
            boolean gear = in(mx, my, x + tileW - 16, y, 16, 16);
            if (button == 1 || gear || ModuleCatalog.isSettingsOnly(m)) {
                if (m.hasSettings()) { open = m; scrollTarget = 0; scroll = 0; }
            } else {
                m.toggle();
                PkLegacy.moduleChanged(m);
            }
            return;
        }
    }

    @Override
    protected void mouseReleased(int mx, int my, int button) {
        panel.release();
    }

    @Override
    protected void keyPressed(char c, int key) {
        if (key == Keyboard.KEY_ESCAPE) {
            if (open != null) { open = null; return; }
            if (!query.isEmpty()) { query = ""; refresh(); return; }
            close();
            return;
        }
        if (open != null) {
            if (key == Keyboard.KEY_BACK || key == Keyboard.KEY_LEFT) open = null;
            return;
        }
        if (key == Keyboard.KEY_TAB) {
            Modules.Category[] all = Modules.Category.values();
            category = lastCategory = all[(category.ordinal() + (hasShiftDown() ? all.length - 1 : 1)) % all.length];
            selected = -1;
            refresh();
            return;
        }
        if (key == Keyboard.KEY_BACK) {
            if (!query.isEmpty()) { query = query.substring(0, query.length() - 1); refresh(); }
            return;
        }
        int n = shown.size();
        if (n > 0 && (key == Keyboard.KEY_RIGHT || key == Keyboard.KEY_LEFT || key == Keyboard.KEY_DOWN || key == Keyboard.KEY_UP)) {
            if (selected < 0) selected = 0;
            else if (key == Keyboard.KEY_RIGHT) selected = Math.min(n - 1, selected + 1);
            else if (key == Keyboard.KEY_LEFT) selected = Math.max(0, selected - 1);
            else if (key == Keyboard.KEY_DOWN) selected = Math.min(n - 1, selected + cols);
            else selected = Math.max(0, selected - cols);
            float rowTop = (selected / Math.max(1, cols)) * (TILE_H + GAP);
            if (rowTop < scrollTarget) scrollTarget = rowTop;
            if (rowTop + TILE_H > scrollTarget + gh) scrollTarget = rowTop + TILE_H - gh;
            return;
        }
        if ((key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) && selected >= 0 && selected < n) {
            Modules.Module m = shown.get(selected);
            if (hasShiftDown() || ModuleCatalog.isSettingsOnly(m)) { if (m.hasSettings()) open = m; }
            else { m.toggle(); PkLegacy.moduleChanged(m); }
            return;
        }
        if (c >= 32 && c != 127 && query.length() < 32 && key != PkLegacy.keyMenu.getCode()) {
            query += c;
            selected = 0;
            refresh();
        } else if (key == PkLegacy.keyMenu.getCode()) {
            close();
        }
    }
}
