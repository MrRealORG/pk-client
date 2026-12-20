package gg.pk.client.screen;

import gg.pk.client.config.PkConfig;
import gg.pk.client.menu.ModuleRegistry;
import gg.pk.client.menu.ModuleRegistry.Category;
import gg.pk.client.menu.ModuleRegistry.Choice;
import gg.pk.client.menu.ModuleRegistry.Module;
import gg.pk.client.menu.ModuleRegistry.Setting;
import gg.pk.client.menu.ModuleRegistry.Slider;
import gg.pk.client.menu.ModuleRegistry.Toggle;
import gg.pk.client.menu.PkModules;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.PkFont;
import gg.pk.client.util.Colors;
import gg.pk.client.util.Ease;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * PK Settings: the compact list view of every PK module. Dark, flat, one solid PK red (#F2333F), no gradients.
 * Left: categories with counts. Right: one row per module with its switch; a row with settings opens in place
 * (switches, sliders, choices, and "Open editor" for modules with their own editor). Everything animates briefly
 * (open, switch knobs, rows opening, scrolling) and is instant with Reduce motion.
 *
 * <p>Keyboard: type to search, Up/Down to move, Enter or Space to switch, Right/Left to open/close a row's settings,
 * Tab for the next category, Esc clears the search, then closes. It reads and writes the same module registry as the
 * tile menu ({@link PkModules}), so both views always agree.
 */
public class PkSettingsScreen extends Screen {
    // Flat PK palette (dark only, by design of this view).
    static final int BG = 0xFF0E0F12, PANEL = 0xFF16171B, ROW_HOT = 0xFF1E1F25, LINE = 0xFF25262D, WELL = 0xFF0A0B0D,
            INK = 0xFFF3F1EE, SOFT = 0xFFB9BBC6, MUTED = 0xFF7D7F8C, RED = 0xFFF2333F, RED_DARK = 0xFFAE252D, KNOB_OFF = 0xFF5B5D68;
    private static final long OPEN_MS = 160;
    private static final int ROW_H = 28, SET_H = 18, RAIL_W = 92, HEAD_H = 30, FOOT_H = 16;
    private static Category lastCategory = Category.ALL;

    private final Screen parent;
    private final ModuleRegistry reg = PkModules.registry();
    private Category category = lastCategory;
    private final StringBuilder query = new StringBuilder();
    private List<Module> shown = List.of();
    private String expanded;
    private int focus = -1;
    private float scroll, scrollTarget, maxScroll;
    private long openedAt, closingAt, lastFrame;
    private final Map<String, float[]> anim = new HashMap<>();   // id -> {switch 0..1, open 0..1, hover 0..1}
    private Slider dragging;
    private int dragX0, dragW;

    // layout
    private int px, py, pw, ph, listX, listY, listW, listH;
    private boolean compact;

    public PkSettingsScreen(Screen parent) {
        super(Text.literal("PK Settings"));
        this.parent = parent;
    }

    private static boolean reduce() { return PkConfig.get().reduceMotion; }

    @Override
    protected void init() {
        if (openedAt == 0) openedAt = Util.getMeasuringTimeMs();
        compact = width < 420;
        pw = Math.min(compact ? width - 8 : 600, width - 16);
        ph = Math.min(height - 16, 380);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        int rail = compact ? 0 : RAIL_W;
        listX = px + rail + 8;
        listY = py + HEAD_H + (compact ? 16 : 6);
        listW = px + pw - 8 - listX;
        listH = py + ph - FOOT_H - 4 - listY;
        refresh();
    }

    private void refresh() {
        shown = query.isEmpty() ? reg.in(category) : reg.search(category, query.toString());
        if (focus >= shown.size()) focus = shown.isEmpty() ? -1 : shown.size() - 1;
    }

    // ------------------------------------------------------------------ geometry

    private int rowHeight(Module m) {
        float open = a(m)[1];
        return ROW_H + Math.round(open * expandedHeight(m));
    }

    private int expandedHeight(Module m) {
        int n = m.settings().size() + (m.editor() != null ? 1 : 0) + (m.serverNote() != null ? 1 : 0);
        return n == 0 ? 0 : n * SET_H + 6;
    }

    private float[] a(Module m) {
        return anim.computeIfAbsent(m.id(), k -> new float[]{m.on() ? 1 : 0, 0, 0});
    }

    private float openAnim() {
        long now = Util.getMeasuringTimeMs();
        if (closingAt > 0) return reduce() ? 0 : 1 - Ease.outCubic(Ease.progress(closingAt, OPEN_MS));
        return reduce() ? 1 : Ease.outCubic(Ease.progress(openedAt, OPEN_MS));
    }

    // ------------------------------------------------------------------ render

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float t = openAnim();
        boolean world = client != null && client.world != null;
        if (world && PkConfig.get().menuBlur > 0) gg.pk.client.visual.PkBlur.behindMenu(ctx);
        int dim = world ? 0xB0000000 : BG;
        ctx.fill(0, 0, width, height, Colors.withAlpha(dim, ((dim >>> 24) / 255f) * t));
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        long now = Util.getMeasuringTimeMs();
        float dt = lastFrame == 0 ? 16 : Math.min(100, now - lastFrame);
        lastFrame = now;
        if (closingAt > 0 && openAnim() <= 0.01f) { finishClose(); return; }
        step(dt, mx, my);
        renderBackground(ctx, mx, my, delta);
        float t = openAnim();
        if (t <= 0.01f) return;
        TextRenderer tr = textRenderer;
        ctx.getMatrices().push();
        ctx.getMatrices().translate(0, (1 - t) * 8, 0);
        int alpha = Math.round(255 * t);
        // panel
        ctx.fill(px, py, px + pw, py + ph, Colors.withAlpha(PANEL, t));
        outline(ctx, px, py, pw, ph, Colors.withAlpha(LINE, t));
        renderHeader(ctx, tr, mx, my, alpha);
        if (!compact) renderRail(ctx, tr, mx, my);
        else renderCategoryStrip(ctx, tr, mx, my);
        renderList(ctx, tr, mx, my);
        renderFooter(ctx, tr, mx, my);
        ctx.getMatrices().pop();
    }

    private void step(float dt, int mx, int my) {
        boolean instant = reduce();
        scroll = instant ? scrollTarget : Ease.approach(scroll, scrollTarget, dt, 90);
        for (Module m : shown) {
            float[] s = a(m);
            s[0] = instant ? (m.on() ? 1 : 0) : Ease.approach(s[0], m.on() ? 1 : 0, dt, 110);
            s[1] = instant ? (m.id().equals(expanded) ? 1 : 0) : Ease.approach(s[1], m.id().equals(expanded) ? 1 : 0, dt, 140);
        }
        int total = 0;
        for (Module m : shown) total += rowHeight(m);
        maxScroll = Math.max(0, total - listH);
        scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
        scroll = Math.max(0, Math.min(maxScroll, scroll));
    }

    private void renderHeader(DrawContext ctx, TextRenderer tr, int mx, int my, int alpha) {
        int x = px + 8, y = py + 6;
        ctx.fill(x, y, x + 18, y + 18, RED);
        PkFont.drawBlock(ctx, tr, "PK", x + 9 - PkFont.blockWidth(tr, "PK") / 2, y + 6, 0xFFFFFFFF);
        PkFont.drawBold(ctx, tr, "Settings", x + 24, y + 2, INK);
        String sub = reg.countOn() + " on \u00b7 " + reg.size() + " modules";
        PkFont.draw(ctx, tr, sub, x + 24, y + 11, MUTED);
        // close
        int cx = px + pw - 8 - 18;
        boolean hotX = in(mx, my, cx, y, 18, 18);
        ctx.fill(cx, y, cx + 18, y + 18, hotX ? RED : ROW_HOT);
        PkFont.draw(ctx, tr, "\u00d7", cx + 9 - PkFont.width(tr, "\u00d7") / 2, y + 5, INK);
        // search
        int sw = searchW(tr), sx = cx - 6 - sw;
        ctx.fill(sx, y, sx + sw, y + 18, WELL);
        outline(ctx, sx, y, sw, 18, query.isEmpty() ? LINE : RED);
        String q = query.toString();
        if (q.isEmpty()) PkFont.draw(ctx, tr, "Search\u2026 (just type)", sx + 6, y + 5, MUTED);
        else {
            String fit = PkDraw.ellipsize(tr, q, sw - 14);
            PkFont.draw(ctx, tr, fit, sx + 6, y + 5, INK);
            if ((Util.getMeasuringTimeMs() / 500) % 2 == 0) ctx.fill(sx + 7 + PkFont.width(tr, fit), y + 4, sx + 8 + PkFont.width(tr, fit), y + 14, RED);
        }
        ctx.fill(px, py + HEAD_H, px + pw, py + HEAD_H + 1, LINE);
    }

    private int searchW(TextRenderer tr) {
        return Math.max(70, Math.min(170, pw - 8 - 18 - 6 - 24 - PkFont.width(tr, "999 on \u00b7 999 modules") - 24));
    }

    private void renderRail(DrawContext ctx, TextRenderer tr, int mx, int my) {
        int x = px + 1, y = py + HEAD_H + 6;
        ctx.fill(px + RAIL_W, py + HEAD_H + 1, px + RAIL_W + 1, py + ph - FOOT_H - 2, LINE);
        for (Category c : Category.values()) {
            int n = reg.count(c);
            if (n == 0 && c != Category.ALL) continue;
            boolean sel = c == category, hot = in(mx, my, x, y, RAIL_W - 2, 16);
            if (sel) { ctx.fill(x, y, x + RAIL_W - 2, y + 16, ROW_HOT); ctx.fill(x, y, x + 2, y + 16, RED); }
            else if (hot) ctx.fill(x, y, x + RAIL_W - 2, y + 16, 0xFF1A1B20);
            PkFont.draw(ctx, tr, c.title, x + 8, y + 4, sel ? INK : hot ? SOFT : MUTED);
            String cnt = Integer.toString(n);
            PkFont.draw(ctx, tr, cnt, x + RAIL_W - 8 - PkFont.width(tr, cnt), y + 4, MUTED);
            y += 17;
        }
    }

    private void renderCategoryStrip(DrawContext ctx, TextRenderer tr, int mx, int my) {
        int x = listX, y = py + HEAD_H + 3;
        for (Category c : Category.values()) {
            if (reg.count(c) == 0 && c != Category.ALL) continue;
            int w = PkFont.width(tr, c.title) + 8;
            if (x + w > px + pw - 8) break;
            boolean sel = c == category;
            ctx.fill(x, y, x + w, y + 11, sel ? RED : ROW_HOT);
            PkFont.draw(ctx, tr, c.title, x + 4, y + 2, sel ? 0xFFFFFFFF : SOFT);
            x += w + 3;
        }
    }

    private void renderList(DrawContext ctx, TextRenderer tr, int mx, int my) {
        ctx.enableScissor(listX, listY, listX + listW, listY + listH);
        int y = listY - Math.round(scroll);
        if (shown.isEmpty()) PkFont.draw(ctx, tr, "Nothing matches. Try another word.", listX + 4, listY + 6, MUTED);
        for (int i = 0; i < shown.size(); i++) {
            Module m = shown.get(i);
            int h = rowHeight(m);
            if (y + h >= listY && y <= listY + listH) drawRow(ctx, tr, m, i, listX, y, listW, h, mx, my);
            y += h;
        }
        ctx.disableScissor();
        if (maxScroll > 0) {
            int track = listH, thumb = Math.max(16, Math.round(track * (listH / (float) (listH + maxScroll))));
            int ty = listY + Math.round((track - thumb) * (scroll / maxScroll));
            ctx.fill(listX + listW + 3, ty, listX + listW + 5, ty + thumb, LINE);
        }
    }

    private void drawRow(DrawContext ctx, TextRenderer tr, Module m, int index, int x, int y, int w, int h, int mx, int my) {
        float[] s = a(m);
        boolean hot = in(mx, my, x, y, w, ROW_H) && my >= listY && my < listY + listH;
        boolean foc = index == focus;
        if (hot || foc || s[1] > 0.01f) ctx.fill(x, y, x + w, y + h - 1, ROW_HOT);
        if (foc) ctx.fill(x, y, x + 2, y + ROW_H - 1, RED);
        ctx.fill(x, y + h - 1, x + w, y + h, LINE);
        // name + about
        int sx = x + w - 8 - 20;
        int textW = sx - x - 18;
        PkFont.draw(ctx, tr, PkDraw.ellipsize(tr, m.name(), textW), x + 8, y + 4, m.on() ? INK : SOFT);
        PkFont.draw(ctx, tr, PkDraw.ellipsize(tr, m.about(), textW), x + 8, y + 15, MUTED);
        // settings chevron
        if (expandedHeight(m) > 0) {
            String chev = s[1] > 0.5f ? "\u2212" : "+";
            PkFont.draw(ctx, tr, chev, sx - 12, y + 10, s[1] > 0.5f ? RED : MUTED);
        }
        drawSwitch(ctx, sx, y + 9, s[0]);
        // settings
        if (s[1] > 0.01f) {
            int sy = y + ROW_H + 2;
            int ix = x + 14, iw = w - 22;
            ctx.fill(x + 8, y + ROW_H, x + 9, y + h - 4, RED);
            if (m.serverNote() != null) {
                PkFont.draw(ctx, tr, PkDraw.ellipsize(tr, m.serverNote(), iw), ix, sy + 5, MUTED);
                sy += SET_H;
            }
            for (Setting st : m.settings()) {
                drawSetting(ctx, tr, st, ix, sy, iw, mx, my);
                sy += SET_H;
            }
            if (m.editor() != null) {
                String label = "Open editor";
                int bw = PkFont.width(tr, label) + 14;
                boolean hb = in(mx, my, ix, sy + 2, bw, 14);
                ctx.fill(ix, sy + 2, ix + bw, sy + 16, hb ? RED : PANEL);
                outline(ctx, ix, sy + 2, bw, 14, RED);
                PkFont.draw(ctx, tr, label, ix + 7, sy + 5, INK);
            }
        }
    }

    private void drawSetting(DrawContext ctx, TextRenderer tr, Setting st, int x, int y, int w, int mx, int my) {
        if (st instanceof Toggle t) {
            boolean on = safe(t);
            PkFont.draw(ctx, tr, PkDraw.ellipsize(tr, t.label(), w - 30), x, y + 5, SOFT);
            drawSwitch(ctx, x + w - 20, y + 4, on ? 1 : 0);
        } else if (st instanceof Slider sl) {
            int v = sl.get().getAsInt();
            String val = v + sl.unit();
            int tw = Math.min(140, w / 3);
            int tx = x + w - tw - PkFont.width(tr, "000 blocks") - 4;
            PkFont.draw(ctx, tr, PkDraw.ellipsize(tr, sl.label(), tx - x - 6), x, y + 5, SOFT);
            float f = (v - sl.min()) / (float) Math.max(1, sl.max() - sl.min());
            ctx.fill(tx, y + 8, tx + tw, y + 10, WELL);
            ctx.fill(tx, y + 8, tx + Math.round(tw * f), y + 10, RED);
            int kx = tx + Math.round(tw * f) - 2;
            boolean hk = dragging == sl || in(mx, my, tx - 2, y + 2, tw + 4, 14);
            ctx.fill(kx, y + 5, kx + 5, y + 13, hk ? 0xFFFFFFFF : 0xFFE4E5EA);
            PkFont.draw(ctx, tr, val, tx + tw + 6, y + 5, INK);
        } else if (st instanceof Choice ch) {
            String cur = ch.currentLabel();
            int cw = PkFont.width(tr, cur) + 16;
            int cx = x + w - cw;
            PkFont.draw(ctx, tr, PkDraw.ellipsize(tr, ch.label(), cx - x - 6), x, y + 5, SOFT);
            boolean hc = in(mx, my, cx, y + 2, cw, 14);
            ctx.fill(cx, y + 2, cx + cw, y + 16, hc ? ROW_HOT : WELL);
            outline(ctx, cx, y + 2, cw, 14, hc ? RED : LINE);
            PkFont.draw(ctx, tr, cur, cx + 6, y + 5, INK);
            PkFont.draw(ctx, tr, "\u203a", cx + cw - 7, y + 5, RED);
        }
    }

    /** 20x10 switch: well when off, solid PK red when on; the knob slides with {@code t}. Flat, no gradient. */
    static void drawSwitch(DrawContext ctx, int x, int y, float t) {
        int fill = Colors.mix(WELL, RED, Math.max(0, Math.min(1, t)));
        ctx.fill(x, y, x + 20, y + 10, fill);
        outline(ctx, x, y, 20, 10, t > 0.5f ? RED_DARK : LINE);
        int kx = x + 1 + Math.round(Math.max(0, Math.min(1, t)) * 10);
        ctx.fill(kx, y + 1, kx + 8, y + 9, t > 0.5f ? 0xFFFFFFFF : KNOB_OFF);
    }

    private void renderFooter(DrawContext ctx, TextRenderer tr, int mx, int my) {
        int y = py + ph - FOOT_H;
        ctx.fill(px, y - 2, px + pw, y - 1, LINE);
        String hint = compact ? "Type to search \u00b7 Esc close" : "Type to search \u00b7 \u2191\u2193 move \u00b7 Enter switch \u00b7 \u2192 settings \u00b7 Tab category \u00b7 Esc close";
        PkFont.draw(ctx, tr, PkDraw.ellipsize(tr, hint, pw - 150), px + 8, y + 3, MUTED);
        int bx = px + pw - 8;
        for (String label : new String[]{"Tiles", "Edit HUD"}) {
            int bw = PkFont.width(tr, label) + 10;
            bx -= bw;
            boolean hot = in(mx, my, bx, y, bw, 13);
            ctx.fill(bx, y, bx + bw, y + 13, hot ? RED : ROW_HOT);
            PkFont.draw(ctx, tr, label, bx + 5, y + 3, INK);
            bx -= 4;
        }
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        TextRenderer tr = textRenderer;
        int hy = py + 6;
        if (in(mx, my, px + pw - 8 - 18, hy, 18, 18)) { click(); close(); return true; }
        // footer buttons
        int fy = py + ph - FOOT_H, bx = px + pw - 8;
        String[] labels = {"Tiles", "Edit HUD"};
        for (int i = 0; i < labels.length; i++) {
            int bw = PkFont.width(tr, labels[i]) + 10;
            bx -= bw;
            if (in(mx, my, bx, fy, bw, 13)) {
                click();
                if (i == 0) { PkConfig.get().menuOpens = "tiles"; PkConfig.save(); client.setScreen(new gg.pk.client.menu.PkMenuOverlay(parent)); }
                else client.setScreen(new HudEditorScreen(this));
                return true;
            }
            bx -= 4;
        }
        // categories
        if (!compact) {
            int y = py + HEAD_H + 6;
            for (Category c : Category.values()) {
                if (reg.count(c) == 0 && c != Category.ALL) continue;
                if (in(mx, my, px + 1, y, RAIL_W - 2, 16)) { click(); setCategory(c); return true; }
                y += 17;
            }
        } else {
            int x = listX, y = py + HEAD_H + 3;
            for (Category c : Category.values()) {
                if (reg.count(c) == 0 && c != Category.ALL) continue;
                int w = PkFont.width(tr, c.title) + 8;
                if (in(mx, my, x, y, w, 11)) { click(); setCategory(c); return true; }
                x += w + 3;
            }
        }
        // rows
        if (my >= listY && my < listY + listH && mx >= listX && mx < listX + listW) {
            int y = listY - Math.round(scroll);
            for (int i = 0; i < shown.size(); i++) {
                Module m = shown.get(i);
                int h = rowHeight(m);
                if (my >= y && my < y + h) {
                    focus = i;
                    if (my < y + ROW_H) {
                        int sx = listX + listW - 8 - 20;
                        boolean onSwitch = mx >= sx - 4 && mx < sx + 24;
                        if (button == 1 || (!onSwitch && expandedHeight(m) > 0)) toggleExpand(m);
                        else { m.toggle(); }
                        click();
                        return true;
                    }
                    return clickSettings(m, mx, my, y, button);
                }
                y += h;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    private boolean clickSettings(Module m, double mx, double my, int rowY, int button) {
        int sy = rowY + ROW_H + 2;
        int ix = listX + 14, iw = listW - 22;
        if (m.serverNote() != null) sy += SET_H;
        for (Setting st : m.settings()) {
            if (my >= sy && my < sy + SET_H) {
                if (st instanceof Toggle t) { t.set().accept(!safe(t)); click(); }
                else if (st instanceof Choice ch) {
                    int i = ch.ids().indexOf(ch.get().get());
                    int n = ch.ids().size();
                    ch.set().accept(button == 1 ? ch.ids().get(((i < 0 ? 0 : i) - 1 + n) % n) : ch.next());
                    click();
                } else if (st instanceof Slider sl) {
                    int tw = Math.min(140, iw / 3);
                    int tx = ix + iw - tw - PkFont.width(textRenderer, "000 blocks") - 4;
                    dragging = sl; dragX0 = tx; dragW = tw;
                    dragTo(mx);
                }
                return true;
            }
            sy += SET_H;
        }
        if (m.editor() != null && my >= sy && my < sy + SET_H) { click(); m.editor().run(); return true; }
        return true;
    }

    private void dragTo(double mx) {
        if (dragging == null) return;
        float f = (float) ((mx - dragX0) / Math.max(1, dragW));
        f = Math.max(0, Math.min(1, f));
        int raw = dragging.min() + Math.round(f * (dragging.max() - dragging.min()));
        int st = Math.max(1, dragging.step());
        int v = dragging.clamp(dragging.min() + Math.round((raw - dragging.min()) / (float) st) * st);
        if (v != dragging.get().getAsInt()) dragging.set().accept(v);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging != null) { dragTo(mx); return true; }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragging != null) { dragging = null; PkConfig.flush(true); return true; }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget - (float) v * 30));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        switch (key) {
            case GLFW.GLFW_KEY_ESCAPE -> {
                if (!query.isEmpty()) { query.setLength(0); refresh(); return true; }
                close();
                return true;
            }
            case GLFW.GLFW_KEY_BACKSPACE -> {
                if (!query.isEmpty()) { query.setLength(query.length() - 1); focus = 0; refresh(); scrollTarget = 0; }
                return true;
            }
            case GLFW.GLFW_KEY_DOWN -> { moveFocus(1); return true; }
            case GLFW.GLFW_KEY_UP -> { moveFocus(-1); return true; }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> {
                if (key == GLFW.GLFW_KEY_SPACE && !query.isEmpty()) return super.keyPressed(key, scan, mods);
                if (focus >= 0 && focus < shown.size()) { shown.get(focus).toggle(); click(); }
                return true;
            }
            case GLFW.GLFW_KEY_RIGHT -> { if (focus >= 0 && focus < shown.size()) { Module m = shown.get(focus); if (expandedHeight(m) > 0) expanded = m.id(); } return true; }
            case GLFW.GLFW_KEY_LEFT -> { expanded = null; return true; }
            case GLFW.GLFW_KEY_TAB -> {
                Category[] all = Category.values();
                int i = category.ordinal();
                for (int k = 1; k <= all.length; k++) {
                    Category c = all[(i + ((mods & GLFW.GLFW_MOD_SHIFT) != 0 ? -k + all.length * 2 : k)) % all.length];
                    if (c == Category.ALL || reg.count(c) > 0) { setCategory(c); break; }
                }
                return true;
            }
            default -> {}
        }
        if (gg.pk.client.PkClient.menuKey != null && gg.pk.client.PkClient.menuKey.matchesKey(key, scan) && query.isEmpty()) { close(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char chr, int mods) {
        if (chr >= ' ' && chr != 127 && query.length() < 32) {
            query.append(chr);
            focus = 0;
            scrollTarget = 0;
            refresh();
            return true;
        }
        return super.charTyped(chr, mods);
    }

    private void moveFocus(int d) {
        if (shown.isEmpty()) return;
        focus = focus < 0 ? 0 : Math.max(0, Math.min(shown.size() - 1, focus + d));
        // keep the focused row visible
        int y = 0;
        for (int i = 0; i < focus; i++) y += rowHeight(shown.get(i));
        int h = rowHeight(shown.get(focus));
        if (y < scrollTarget) scrollTarget = y;
        else if (y + h > scrollTarget + listH) scrollTarget = y + h - listH;
    }

    private void toggleExpand(Module m) {
        if (expandedHeight(m) == 0) return;
        expanded = m.id().equals(expanded) ? null : m.id();
    }

    private void setCategory(Category c) {
        category = c;
        lastCategory = c;
        expanded = null;
        focus = -1;
        scrollTarget = 0;
        refresh();
    }

    // ------------------------------------------------------------------ helpers

    private static boolean safe(Toggle t) {
        try { return t.get().getAsBoolean(); } catch (RuntimeException e) { return false; }
    }

    private void click() { if (client != null) PkButton.playClick(client.getSoundManager()); }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    static void outline(DrawContext ctx, int x, int y, int w, int h, int c) {
        ctx.fill(x, y, x + w, y + 1, c);
        ctx.fill(x, y + h - 1, x + w, y + h, c);
        ctx.fill(x, y + 1, x + 1, y + h - 1, c);
        ctx.fill(x + w - 1, y + 1, x + w, y + h - 1, c);
    }

    @Override
    public void close() {
        PkConfig.flush(true);
        if (reduce() || closingAt > 0) { finishClose(); return; }
        closingAt = Util.getMeasuringTimeMs();
    }

    private void finishClose() {
        if (client != null) client.setScreen(parent);
    }

    /** Dev screenshots: open a module's settings. */
    public void devExpand(String id) {
        for (int i = 0; i < shown.size(); i++) if (shown.get(i).id().equals(id)) {
            expanded = id;
            focus = i;
            int y = 0;
            for (int k = 0; k < i; k++) y += rowHeight(shown.get(k));
            scrollTarget = scroll = Math.max(0, y - 4);
        }
    }

    /** Dev screenshots: pick a category. */
    public void devCategory(Category c) { setCategory(c); }

    /** For tests and the module list: the modules this view shows right now. */
    List<Module> shownForTest() { return new ArrayList<>(shown); }
}
