package gg.pk.client.menu;

import gg.pk.client.PkClient;
import gg.pk.client.config.PkConfig;
import gg.pk.client.link.PkLink;
import gg.pk.client.menu.ModuleRegistry.Category;
import gg.pk.client.menu.ModuleRegistry.Choice;
import gg.pk.client.menu.ModuleRegistry.Module;
import gg.pk.client.menu.ModuleRegistry.Setting;
import gg.pk.client.menu.ModuleRegistry.Slider;
import gg.pk.client.menu.ModuleRegistry.Toggle;
import gg.pk.client.ui.Pixel;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.PkIcons;
import gg.pk.client.util.Colors;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * PK Menu (Right Shift): full-screen PK Pixel overlay. Left rail of categories, search, favourites row, and a big
 * tile grid: each module tile has its own 32x32 pixel icon, name, on/off switch and a gear for its settings.
 * Opens and closes with a short eased fade and lift (instant with Reduce motion); scrolling, tile hover and switches
 * animate smoothly; the world behind is softly blurred (PK blur). Keyboard: type to search, arrows to move, Enter to
 * switch, Tab for the next category, right-click or G for settings. docs/CLIENT.md 4.1.
 */
public class PkMenuOverlay extends Screen {
    private static final long ANIM_MS = 180;
    private static Category lastCategory = Category.ALL;   // remembered for the session

    private final Screen parent;
    private final ModuleRegistry reg = PkModules.registry();
    private Category category = lastCategory;
    private final StringBuilder query = new StringBuilder();
    private List<Module> shown = List.of();
    private List<Module> favs = List.of();
    private float scroll, maxScroll, scrollTarget;
    private long lastFrameMs;
    /** Per-module hover and switch animation (0..1), by module id. */
    private final java.util.Map<String, float[]> tileAnim = new java.util.HashMap<>();
    /** Keyboard focus in the grid (-1 = none). */
    private int focus = -1;
    /** When the grid content last changed (category / search), for the slide-in. */
    private long gridChangedAt;
    private long openedAt, closingAt;
    private Module settingsFor;
    /** Slider being dragged in the settings panel (null = none). */
    private Slider dragging;
    private long blink;

    // layout (recomputed in init / on resize)
    private int railX, railW, headerH, contentX, contentY, contentW, contentH, tileW, tileH, cols, gap;
    private boolean compact;
    private int favY, favH, gridY;

    public PkMenuOverlay(Screen parent) {
        super(Text.literal("PK Menu"));
        this.parent = parent;
    }

    // ------------------------------------------------------------------ layout

    @Override
    protected void init() {
        Pixel.applyMode(PkConfig.get().lightMode);
        if (openedAt == 0) openedAt = Util.getMeasuringTimeMs();
        compact = width < 420;
        int m = compact ? 6 : 12;
        headerH = 30;
        railX = m;
        railW = compact ? 26 : 96;
        contentX = railX + railW + (compact ? 6 : 10);
        contentY = m + headerH + 6;
        contentW = width - contentX - m;
        contentH = height - contentY - m - 16;   // footer line
        gap = compact ? 4 : 6;
        tileH = compact ? 56 : 66;
        int want = compact ? 58 : 76;
        cols = Math.max(2, (contentW + gap) / (want + gap));
        tileW = (contentW - (cols - 1) * gap) / cols;
        refreshList();
    }

    private void refreshList() {
        String q = query.toString();
        shown = reg.search(category, q);
        favs = q.isEmpty() && category == Category.ALL ? reg.favourites(PkConfig.get().favourites) : List.of();
        int maxFav = Math.max(1, contentW / ((compact ? 46 : 56) + 4));
        if (favs.size() > maxFav) favs = favs.subList(0, maxFav);
        favH = favs.isEmpty() ? 0 : (compact ? 52 : 60);
        favY = contentY + 12;
        gridY = contentY + (favs.isEmpty() ? 14 : 14 + favH + 18);
        int rows = (shown.size() + cols - 1) / cols;
        int gridH = rows * (tileH + gap);
        maxScroll = Math.max(0, gridY + gridH - (contentY + contentH));
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        scrollTarget = Math.max(0, Math.min(scrollTarget, maxScroll));
        if (focus >= shown.size()) focus = shown.isEmpty() ? -1 : shown.size() - 1;
        gridChangedAt = Util.getMeasuringTimeMs();
    }

    private float anim() {
        if (PkConfig.get().reduceMotion) return closingAt != 0 ? 0f : 1f;
        long now = Util.getMeasuringTimeMs();
        float t = closingAt != 0 ? 1f - (now - closingAt) / (float) ANIM_MS : (now - openedAt) / (float) ANIM_MS;
        t = Math.max(0f, Math.min(1f, t));
        return closingAt != 0 ? t * t * t : gg.pk.client.util.Ease.outCubic(t);   // ease out on open, ease in on close
    }

    // ------------------------------------------------------------------ render

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        // in a world: soft PK blur of the game behind, then a dim; on the title screen: solid PK background
        float a = anim();
        boolean world = client != null && client.world != null;
        if (world && PkConfig.get().menuBlur > 0) gg.pk.client.visual.PkBlur.behindMenu(ctx);
        int base = world ? ((Pixel.BG & 0xFFFFFF) | (PkConfig.get().menuBlur > 0 ? 0xC0000000 : 0xE0000000)) : Pixel.BG;
        ctx.fill(0, 0, width, height, Colors.withAlpha(base, ((base >>> 24) / 255f) * a));
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        float a = anim();
        if (closingAt != 0 && a <= 0f) { finishClose(); return; }
        renderBackground(ctx, mx, my, delta);
        if (a <= 0.01f) return;
        stepAnimations();
        int lift = Math.round((1f - a) * 10);
        ctx.getMatrices().push();
        float sc = 0.985f + 0.015f * a;
        ctx.getMatrices().translate(width / 2f, height / 2f + lift, 0);
        ctx.getMatrices().scale(sc, sc, 1f);
        ctx.getMatrices().translate(-width / 2f, -height / 2f, 0);
        TextRenderer tr = textRenderer;
        boolean modal = settingsFor != null;
        int hmx = modal ? -1 : mx, hmy = modal ? -1 : my - lift;

        renderHeader(ctx, tr, hmx, hmy);
        renderRail(ctx, tr, hmx, hmy);
        renderContent(ctx, tr, hmx, hmy);
        renderFooter(ctx, tr);
        if (modal) renderSettings(ctx, tr, mx, my - lift);
        else renderTooltip(ctx, tr, hmx, hmy);
        ctx.getMatrices().pop();
    }

    /** Frame-rate independent smoothing for scroll, hover and switches. */
    private void stepAnimations() {
        long now = Util.getMeasuringTimeMs();
        float dt = lastFrameMs == 0 ? 16f : Math.min(100f, now - lastFrameMs);
        lastFrameMs = now;
        boolean instant = PkConfig.get().reduceMotion;
        float k = instant ? 1f : (float) (1.0 - Math.exp(-dt / 70.0));
        scroll += (scrollTarget - scroll) * k;
        if (Math.abs(scrollTarget - scroll) < 0.25f) scroll = scrollTarget;
        float kt = instant ? 1f : (float) (1.0 - Math.exp(-dt / 55.0));
        for (Module m : shown) {
            float[] st = tileAnim.computeIfAbsent(m.id(), id -> new float[]{0f, m.on() ? 1f : 0f});
            st[1] += ((m.on() ? 1f : 0f) - st[1]) * kt;
        }
    }

    private float hoverOf(Module m, boolean hot) {
        float[] st = tileAnim.computeIfAbsent(m.id(), id -> new float[]{0f, m.on() ? 1f : 0f});
        float target = hot ? 1f : 0f;
        st[0] += (target - st[0]) * (PkConfig.get().reduceMotion ? 1f : 0.35f);
        return st[0];
    }

    private float switchOf(Module m) {
        float[] st = tileAnim.get(m.id());
        return st == null ? (m.on() ? 1f : 0f) : st[1];
    }

    private void renderHeader(DrawContext ctx, TextRenderer tr, int mx, int my) {
        int y = railX;
        // logo: red PK block + MENU
        int lx = railX;
        Pixel.bevel(ctx, lx, y + 3, 24, 24, Pixel.accent(), true);
        PkFont.drawBlock(ctx, tr, "PK", lx + 12 - PkFont.blockWidth(tr, "PK") / 2, y + 11, Pixel.WHITE);
        if (!compact) Pixel.heading(ctx, tr, "MENU", lx + 30, y + 8, 2, Pixel.INK);
        // right: close, edit HUD, status chip
        int cx = width - railX - 22;
        boolean hotX = in(mx, my, cx, y + 4, 22, 22);
        Pixel.bevel(ctx, cx, y + 4, 22, 22, hotX ? Pixel.accent() : Pixel.PANEL_HI, true);
        PkFont.drawBlock(ctx, tr, "X", cx + 11 - PkFont.blockWidth(tr, "X") / 2, y + 11, Pixel.WHITE);
        int ex = cx - 6 - editHudW(tr);
        boolean hotE = in(mx, my, ex, y + 4, editHudW(tr), 22);
        Pixel.button(ctx, tr, ex, y + 4, editHudW(tr), 22, "EDIT HUD", false, hotE, false, true);
        // r3: switch to the compact settings list
        int lx2 = ex - 6 - listW(tr);
        boolean hotL = in(mx, my, lx2, y + 4, listW(tr), 22);
        Pixel.button(ctx, tr, lx2, y + 4, listW(tr), 22, "LIST", false, hotL, false, true);
        String st = PkLink.connected() ? "PK CONNECTED" : "OFFLINE";
        int sw = Pixel.chipWidth(tr, st) + 10;
        int sx = lx2 - 8 - sw;
        if (sx > searchX() + searchW(tr) + 6) {
            Pixel.bevel(ctx, sx, y + 9, sw, 13, PkLink.connected() ? 0xFF1E5A36 : Pixel.PANEL_HI, true);
            Pixel.rect(ctx, sx + 4, y + 14, 4, 4, PkLink.connected() ? Pixel.GREEN : Pixel.MUTED);
            PkFont.drawBlock(ctx, tr, st, sx + 11, y + 12, PkLink.connected() ? Pixel.INK : Pixel.SOFT);
        }
        // search box
        int bx = searchX(), bw = searchW(tr);
        Pixel.bevel(ctx, bx, y + 5, bw, 20, Pixel.WELL, false);
        Pixel.icon16(ctx, PkIcons.SEARCH, bx + 4, y + 7, 16, Pixel.MUTED);
        String q = query.toString();
        if (q.isEmpty()) {
            String ph = "Search modules\u2026  (just type)";
            if (PkFont.width(tr, ph) > bw - 30) ph = PkFont.width(tr, "Search modules\u2026") <= bw - 30 ? "Search modules\u2026" : "Search\u2026";
            PkFont.draw(ctx, tr, ph, bx + 24, y + 11, Pixel.MUTED);
        }
        else {
            String fit = PkDraw.ellipsize(tr, q, bw - 30);
            PkFont.draw(ctx, tr, fit, bx + 24, y + 11, Pixel.INK);
            if ((Util.getMeasuringTimeMs() / 500) % 2 == 0) Pixel.rect(ctx, bx + 25 + PkFont.width(tr, fit), y + 10, 1, 10, Pixel.accent());
        }
    }

    private int editHudW(TextRenderer tr) { return PkFont.blockWidth(tr, "EDIT HUD") + 14; }
    private int listW(TextRenderer tr) { return PkFont.blockWidth(tr, "LIST") + 14; }
    private int searchX() { return contentX; }
    private int searchW(TextRenderer tr) { return Math.max(80, Math.min(200, width - contentX - railX - 22 - 12 - editHudW(tr) - 6 - listW(tr) - 120)); }

    private void renderRail(DrawContext ctx, TextRenderer tr, int mx, int my) {
        int y0 = contentY;
        int h = height - y0 - railX - 16;
        Pixel.panel(ctx, railX, y0, railW, h, Pixel.PANEL);
        Category[] cats = Category.values();
        int rowH = compact ? 24 : 22;
        for (int i = 0; i < cats.length; i++) {
            Category c = cats[i];
            int ry = y0 + 4 + i * rowH;
            boolean sel = c == category && query.isEmpty();
            boolean hot = in(mx, my, railX + 2, ry, railW - 4, rowH - 2);
            if (sel) {
                Pixel.rect(ctx, railX + 2, ry, railW - 4, rowH - 2, Pixel.PANEL_HI);
                Pixel.rect(ctx, railX + 2, ry, 2, rowH - 2, Pixel.accent());
            } else if (hot) Pixel.rect(ctx, railX + 2, ry, railW - 4, rowH - 2, Pixel.HOT);
            int icon = PkIcons.byName(c.icon);
            int tint = sel || hot ? 0xFFFFFFFF : Pixel.SOFT;
            Pixel.icon16(ctx, icon, railX + (compact ? 5 : 7), ry + (rowH - 2 - 16) / 2, 16, tint);
            if (!compact) {
                PkFont.drawBlock(ctx, tr, c.title, railX + 27, ry + (rowH - 2 - 7) / 2, sel ? Pixel.INK : Pixel.SOFT);
                String n = Integer.toString(reg.count(c));
                PkFont.draw(ctx, tr, n, railX + railW - 8 - PkFont.width(tr, n), ry + (rowH - 2 - 8) / 2, Pixel.MUTED);
            }
        }
        // bottom: playstyle presets
        if (!compact && h > cats.length * rowH + 40) {
            int by = y0 + h - 26;
            boolean hot = in(mx, my, railX + 4, by, railW - 8, 20);
            Pixel.button(ctx, tr, railX + 4, by, railW - 8, 20, "PLAYSTYLE", false, hot, false, true);
        }
    }

    private void renderContent(DrawContext ctx, TextRenderer tr, int mx, int my) {
        ctx.enableScissor(contentX - 2, contentY, contentX + contentW + 6, contentY + contentH);
        int sc = Math.round(scroll);
        // favourites row
        if (!favs.isEmpty()) {
            int y = favY - sc;
            PkFont.drawBlock(ctx, tr, "FAVOURITES", contentX, contentY + 2 - sc, Pixel.SOFT);
            int fw = compact ? 46 : 56;
            for (int i = 0; i < favs.size(); i++) {
                Module mod = favs.get(i);
                int x = contentX + i * (fw + 4);
                boolean hot = in(mx, my, x, y, fw, favH) && my < contentY + contentH;
                boolean on = mod.on();
                Pixel.panel(ctx, x, y + (hot ? -1 : 0), fw, favH - 4, on ? Pixel.PANEL_HI : Pixel.PANEL);
                if (on) Pixel.rect(ctx, x + 2, y + (hot ? -1 : 0), fw - 4, 2, Pixel.accent());
                int ix = PkIcons.byName(mod.icon());
                if (compact) Pixel.icon16(ctx, ix, x + (fw - 16) / 2, y + 8, 16, on ? Pixel.INK : Pixel.ICON_DIM);
                else Pixel.icon32(ctx, ix, x + (fw - 32) / 2, y + 5 + (hot ? -1 : 0), !on);
                String name = PkDraw.ellipsize(tr, mod.name(), fw - 6);
                PkFont.draw(ctx, tr, name, x + (fw - PkFont.width(tr, name)) / 2, y + favH - 16, on ? Pixel.INK : Pixel.MUTED);
            }
        }
        // section title
        String title = query.isEmpty() ? category.title.toUpperCase(java.util.Locale.ROOT) + "  \u00b7  " + shown.size()
                : shown.size() + (shown.size() == 1 ? " RESULT" : " RESULTS") + " FOR \u201C" + query + "\u201D";
        PkFont.drawBlock(ctx, tr, PkDraw.ellipsize(tr, title, contentW), contentX, gridY - 12 - sc, Pixel.INK);
        if (shown.isEmpty()) {
            PkFont.draw(ctx, tr, "Nothing matches. Try another word.", contentX, gridY + 4 - sc, Pixel.MUTED);
        }
        // tiles (slide in a few pixels when the category or search changes)
        float slide = PkConfig.get().reduceMotion ? 0f : 1f - gg.pk.client.util.Ease.outCubic(Math.min(1f, (Util.getMeasuringTimeMs() - gridChangedAt) / 160f));
        for (int i = 0; i < shown.size(); i++) {
            int x = contentX + (i % cols) * (tileW + gap);
            int y = gridY + (i / cols) * (tileH + gap) - sc + Math.round(slide * (6 + (i / cols) * 2));
            if (y + tileH < contentY || y > contentY + contentH) continue;
            drawTile(ctx, tr, shown.get(i), x, y, mx, my);
        }
        ctx.disableScissor();
        // scrollbar
        if (maxScroll > 0) {
            int trackH = contentH - 4;
            int barH = Math.max(16, (int) (trackH * (contentH / (float) (contentH + maxScroll))));
            int by = contentY + 2 + (int) ((trackH - barH) * (scroll / maxScroll));
            Pixel.rect(ctx, contentX + contentW + 2, contentY + 2, 3, trackH, Pixel.WELL);
            Pixel.rect(ctx, contentX + contentW + 2, by, 3, barH, Pixel.accent());
        }
    }

    private void drawTile(DrawContext ctx, TextRenderer tr, Module mod, int x, int y, int mx, int my) {
        boolean inView = my >= contentY && my < contentY + contentH;
        boolean hot = inView && in(mx, my, x, y, tileW, tileH);
        boolean on = mod.on();
        float hp = hoverOf(mod, hot);
        int lift = Math.round(hp * 2f);
        int ty = y - lift;
        Pixel.shadow(ctx, x, ty, tileW, tileH, 4 + lift);
        Pixel.bevel(ctx, x, ty, tileW, tileH, on ? Pixel.PANEL_HI : Pixel.PANEL, true);
        if (on) {
            Pixel.rect(ctx, x + 2, ty, tileW - 4, 2, Pixel.accent());
            Pixel.frame(ctx, x - 1, ty - 1, tileW + 2, tileH + 2, Colors.withAlpha(Pixel.accent(), 0.55f));
        }
        int icon = PkIcons.byName(mod.icon());
        int iconY = ty + (compact ? 5 : 7);
        if (compact) Pixel.icon16(ctx, icon, x + (tileW - 16) / 2, iconY + 4, 16, on ? Pixel.INK : Pixel.ICON_DIM);
        else Pixel.icon32(ctx, icon, x + (tileW - 32) / 2, iconY, !on);
        String name = PkDraw.ellipsize(tr, mod.name(), tileW - 8);
        PkFont.draw(ctx, tr, name, x + (tileW - PkFont.width(tr, name)) / 2, ty + tileH - 26, on ? Pixel.INK : Pixel.SOFT);
        // bottom row: switch + gear
        int rowY = ty + tileH - 14;
        Pixel.toggle(ctx, x + 5, rowY, on, switchOf(mod));
        if (focus >= 0 && focus < shown.size() && shown.get(focus) == mod)
            Pixel.frame(ctx, x - 2, ty - 2, tileW + 4, tileH + 4, Pixel.accent());
        if (mod.hasSettings()) {
            boolean hotG = hot && in(mx, my, x + tileW - 17, rowY - 2, 14, 14);
            Pixel.icon16(ctx, PkIcons.GEAR, x + tileW - 16, rowY - 1, 12, hotG ? Pixel.accent() : (hot ? 0xFFFFFFFF : 0xFF9A9BA8));
        }
        // favourite star (top-right): gold when pinned, ghost on hover
        boolean fav = PkConfig.get().favourites.contains(mod.id());
        if (fav || hot) {
            boolean hotS = hot && in(mx, my, x + tileW - 15, ty + 2, 13, 13);
            Pixel.icon16(ctx, PkIcons.STAR, x + tileW - 14, ty + 3, 10, fav ? 0xFFFFFFFF : (hotS ? 0xFFC9CAD3 : 0x66FFFFFF));
        }
        if (mod.serverNote() != null && !compact) Pixel.rect(ctx, x + 4, ty + 4, 3, 3, Pixel.MUTED);
    }

    private void renderFooter(DrawContext ctx, TextRenderer tr) {
        int y = height - railX - 11;
        String left = reg.countOn() + " of " + reg.size() + " on  \u00b7  type to search  \u00b7  arrows + Enter  \u00b7  Tab: next category  \u00b7  middle-click: favourite";
        PkFont.draw(ctx, tr, PkDraw.ellipsize(tr, left, width - 2 * railX - 100), contentX, y, Pixel.MUTED);
        String v = "PK Client " + PkClient.version();
        PkFont.draw(ctx, tr, v, width - railX - PkFont.width(tr, v), y, Pixel.MUTED);
    }

    private void renderTooltip(DrawContext ctx, TextRenderer tr, int mx, int my) {
        Module mod = tileAt(mx, my);
        if (mod == null) return;
        String l1 = mod.about();
        String l2 = mod.serverNote();
        int w = Math.max(PkFont.width(tr, l1), l2 == null ? 0 : PkFont.width(tr, l2)) + 12;
        int h = l2 == null ? 16 : 27;
        int x = Math.min(mx + 10, width - w - 6), y = Math.min(my + 12, height - h - 6);
        ctx.getMatrices().push();
        ctx.getMatrices().translate(0, 0, 300);
        Pixel.panel(ctx, x, y, w, h, Pixel.WELL);
        PkFont.draw(ctx, tr, l1, x + 6, y + 4, Pixel.INK);
        if (l2 != null) PkFont.draw(ctx, tr, l2, x + 6, y + 15, Pixel.SOFT);
        ctx.getMatrices().pop();
    }

    // ------------------------------------------------------------------ settings panel

    private int spX, spY, spW, spH;
    private static final int ROW = 20;

    private void layoutSettings() {
        Module mod = settingsFor;
        int rows = mod.settings().size();
        spW = Math.min(250, width - 24);
        int body = rows * ROW + (mod.serverNote() != null ? 14 : 0) + (mod.editor() != null ? 28 : 0);
        spH = Math.min(height - 24, 34 + body + 8);
        if (width > 640) { spX = contentX + contentW - spW; spY = contentY; }
        else { spX = (width - spW) / 2; spY = (height - spH) / 2; }
    }

    private void renderSettings(DrawContext ctx, TextRenderer tr, int mx, int my) {
        layoutSettings();
        ctx.getMatrices().push();
        ctx.getMatrices().translate(0, 0, 200);
        ctx.fill(0, 0, width, height, 0x66000000);
        Module mod = settingsFor;
        Pixel.panel(ctx, spX, spY, spW, spH, Pixel.PANEL);
        Pixel.rect(ctx, spX + 2, spY, spW - 4, 2, Pixel.accent());
        Pixel.icon16(ctx, PkIcons.byName(mod.icon()), spX + 8, spY + 8, 16, 0xFFFFFFFF);
        PkFont.drawBlock(ctx, tr, PkDraw.ellipsize(tr, mod.name().toUpperCase(java.util.Locale.ROOT), spW - 90), spX + 30, spY + 13, Pixel.INK);
        Pixel.toggle(ctx, spX + spW - 52, spY + 11, mod.on(), mod.on() ? 1 : 0);
        boolean hotX = in(mx, my, spX + spW - 24, spY + 7, 16, 16);
        Pixel.bevel(ctx, spX + spW - 24, spY + 7, 16, 16, hotX ? Pixel.accent() : Pixel.PANEL_HI, true);
        PkFont.drawBlock(ctx, tr, "X", spX + spW - 16 - PkFont.blockWidth(tr, "X") / 2, spY + 11, Pixel.WHITE);
        Pixel.rule(ctx, spX + 8, spY + 30, spW - 16, Pixel.RULE);
        int y = spY + 36;
        if (mod.settings().isEmpty() && mod.editor() == null) PkFont.draw(ctx, tr, "No settings: just turn it on or off.", spX + 10, y + 4, Pixel.MUTED);
        for (Setting s : mod.settings()) {
            boolean hot = in(mx, my, spX + 4, y, spW - 8, ROW - 2);
            if (hot) Pixel.rect(ctx, spX + 4, y, spW - 8, ROW - 2, Pixel.HOT);
            PkFont.draw(ctx, tr, PkDraw.ellipsize(tr, s.label(), spW / 2 - 4), spX + 10, y + 5, Pixel.INK);
            int rx = spX + spW - 10;
            if (s instanceof Toggle t) {
                boolean on = t.get().getAsBoolean();
                Pixel.toggle(ctx, rx - 20, y + 4, on, on ? 1 : 0);
            } else if (s instanceof Slider sl) {
                int v = sl.get().getAsInt();
                String val = v + sl.unit();
                int barW = 70, bx = rx - barW - 30;
                Pixel.bevel(ctx, bx, y + 6, barW, 7, Pixel.WELL, false);
                int fill = (int) ((barW - 4) * ((v - sl.min()) / (float) Math.max(1, sl.max() - sl.min())));
                Pixel.rect(ctx, bx + 2, y + 8, fill, 3, Pixel.accent());
                Pixel.rect(ctx, bx + 1 + fill, y + 4, 3, 11, Pixel.WHITE);
                PkFont.draw(ctx, tr, val, rx - PkFont.width(tr, val), y + 5, Pixel.SOFT);
            } else if (s instanceof Choice ch) {
                String val = ch.currentLabel();
                int vw = PkFont.width(tr, val) + 22;
                int cx = rx - vw;
                Pixel.bevel(ctx, cx, y + 2, vw, 15, hot ? Pixel.HOT2 : Pixel.PANEL_HI, true);
                PkFont.draw(ctx, tr, val, cx + 6, y + 5, Pixel.INK);
                PkFont.drawBlock(ctx, tr, "\u25b6", cx + vw - 12, y + 6, Pixel.accent());
                if (ch.ids().get(0).startsWith("#")) {
                    Integer col = Colors.parseHex(ch.get().get());
                    if (col != null) { Pixel.rect(ctx, cx - 12, y + 5, 9, 9, 0xFF000000); Pixel.rect(ctx, cx - 11, y + 6, 7, 7, col); }
                }
            }
            y += ROW;
        }
        if (mod.serverNote() != null) { PkFont.draw(ctx, tr, mod.serverNote(), spX + 10, y + 3, Pixel.SOFT); y += 14; }
        if (mod.editor() != null) {
            boolean hot = in(mx, my, spX + 8, y + 4, spW - 16, 20);
            Pixel.button(ctx, tr, spX + 8, y + 4, spW - 16, 20, editorLabel(mod), true, hot, false, true);
        }
        ctx.getMatrices().pop();
    }

    private static String editorLabel(Module m) {
        if (m.id().equals("pkskins")) return "REFRESH SKINS";
        if (m.id().equals("colours") || m.id().equals("inventory")) return "COLOUR PICKER";
        if (m.id().equals("totempops") || m.id().equals("totems")) return "MOVE ON SCREEN";
        return switch (m.category()) {
            case HUD -> "MOVE ON SCREEN";
            default -> m.id().equals("party") || m.id().equals("day") || m.id().equals("biome") || m.id().equals("reach") || m.id().equals("combo")
                    ? "MOVE ON SCREEN" : "OPEN EDITOR";
        };
    }

    private boolean clickSettings(double mx, double my, int button) {
        layoutSettings();
        Module mod = settingsFor;
        if (!in(mx, my, spX, spY, spW, spH) || in(mx, my, spX + spW - 24, spY + 7, 16, 16)) { settingsFor = null; return true; }
        if (in(mx, my, spX + spW - 52, spY + 9, 22, 14)) { mod.toggle(); click(); return true; }
        int y = spY + 36;
        for (Setting s : mod.settings()) {
            if (in(mx, my, spX + 4, y, spW - 8, ROW - 2)) {
                if (s instanceof Toggle t) t.set().accept(!t.get().getAsBoolean());
                else if (s instanceof Choice ch) {
                    if (button == 1) { int i = ch.ids().indexOf(ch.get().get()); ch.set().accept(ch.ids().get((i - 1 + 2 * ch.ids().size()) % ch.ids().size())); }
                    else ch.set().accept(ch.next());
                } else if (s instanceof Slider sl) {
                    int rx = spX + spW - 10, barW = 70, bx = rx - barW - 30;
                    if (mx >= bx - 4 && mx <= bx + barW + 4) {
                        dragTo(sl, mx);
                        dragging = sl;
                    } else sl.set().accept(sl.clamp(sl.get().getAsInt() + (button == 1 ? -sl.step() : sl.step())));
                }
                click();
                return true;
            }
            y += ROW;
        }
        if (mod.serverNote() != null) y += 14;
        if (mod.editor() != null && in(mx, my, spX + 8, y + 4, spW - 16, 20)) {
            click();
            settingsFor = null;
            mod.editor().run();
            return true;
        }
        return true;
    }

    // ------------------------------------------------------------------ input

    private void dragTo(Slider sl, double mx) {
        int rx = spX + spW - 10, barW = 70, bx = rx - barW - 30;
        float f = (float) Math.max(0, Math.min(1, (mx - bx - 2) / (barW - 4)));
        int v = sl.min() + Math.round(f * (sl.max() - sl.min()) / sl.step()) * sl.step();
        v = sl.clamp(v);
        if (v != sl.get().getAsInt()) sl.set().accept(v);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging != null && settingsFor != null && button == 0) {
            layoutSettings();
            dragTo(dragging, mx);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragging != null) { dragging = null; PkConfig.saveSoon(); return true; }
        return super.mouseReleased(mx, my, button);
    }

    private Module tileAt(double mx, double my) {
        if (my < contentY || my >= contentY + contentH) return null;
        int sc = Math.round(scroll);
        for (int i = 0; i < shown.size(); i++) {
            int x = contentX + (i % cols) * (tileW + gap);
            int y = gridY + (i / cols) * (tileH + gap) - sc;
            if (in(mx, my, x, y, tileW, tileH)) return shown.get(i);
        }
        return null;
    }

    private int tileIndexX(Module m) { return contentX + (shown.indexOf(m) % cols) * (tileW + gap); }
    private int tileIndexY(Module m) { return gridY + (shown.indexOf(m) / cols) * (tileH + gap) - Math.round(scroll); }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (closingAt != 0) return true;
        if (settingsFor != null) return clickSettings(mx, my, button);
        int y = railX;
        // header
        if (in(mx, my, width - railX - 22, y + 4, 22, 22)) { click(); close(); return true; }
        int ex = width - railX - 22 - 6 - editHudW(textRenderer);
        if (in(mx, my, ex, y + 4, editHudW(textRenderer), 22)) { click(); openHudEditor(); return true; }
        int lx2 = ex - 6 - listW(textRenderer);
        if (in(mx, my, lx2, y + 4, listW(textRenderer), 22)) {
            click();
            PkConfig.get().menuOpens = "settings";
            PkConfig.save();
            if (client != null) client.setScreen(new gg.pk.client.screen.PkSettingsScreen(parent));
            return true;
        }
        // rail
        Category[] cats = Category.values();
        int rowH = compact ? 24 : 22;
        for (int i = 0; i < cats.length; i++) {
            int ry = contentY + 4 + i * rowH;
            if (in(mx, my, railX + 2, ry, railW - 4, rowH - 2)) {
                category = lastCategory = cats[i];
                query.setLength(0);
                scroll = scrollTarget = 0;
                focus = -1;
                refreshList();
                click();
                return true;
            }
        }
        int railH = height - contentY - railX - 16;
        if (!compact && railH > cats.length * rowH + 40 && in(mx, my, railX + 4, contentY + railH - 26, railW - 8, 20)) {
            click();
            client.setScreen(new FirstLaunchScreen(this, false));
            return true;
        }
        // favourites
        if (!favs.isEmpty() && my >= contentY && my < contentY + contentH) {
            int fw = compact ? 46 : 56;
            int fy = favY - Math.round(scroll);
            for (int i = 0; i < favs.size(); i++) {
                int x = contentX + i * (fw + 4);
                if (in(mx, my, x, fy, fw, favH - 4)) {
                    Module mod = favs.get(i);
                    if (button == 1) settingsFor = mod.hasSettings() ? mod : null;
                    else if (button == 2) { ModuleRegistry.toggleFavourite(PkConfig.get().favourites, mod.id()); PkModules.changed(); refreshList(); }
                    else mod.toggle();
                    click();
                    return true;
                }
            }
        }
        // tiles
        Module mod = tileAt(mx, my);
        if (mod != null) {
            int x = tileIndexX(mod), ty = tileIndexY(mod);
            boolean gear = in(mx, my, x + tileW - 17, ty + tileH - 16, 14, 14);
            boolean star = in(mx, my, x + tileW - 15, ty + 2, 13, 13);
            if (button == 2 || (button == 0 && star)) {
                ModuleRegistry.toggleFavourite(PkConfig.get().favourites, mod.id());
                PkModules.changed();
                refreshList();
            } else if (button == 1 || (button == 0 && gear && mod.hasSettings())) {
                settingsFor = mod.hasSettings() ? mod : null;
            } else if (button == 0) mod.toggle();
            click();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (settingsFor != null) return true;
        scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget - (float) v * 28));
        return true;
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (settingsFor != null || closingAt != 0) return false;
        if (chr >= ' ' && chr != 127 && query.length() < 32) {
            query.append(chr);
            scroll = scrollTarget = 0;
            focus = 0;
            refreshList();
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (closingAt != 0) return true;
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (settingsFor != null) { settingsFor = null; return true; }
            if (query.length() > 0) { query.setLength(0); refreshList(); return true; }
            close();
            return true;
        }
        if (PkClient.menuKey != null && PkClient.menuKey.matchesKey(keyCode, scanCode) && query.isEmpty()) { close(); return true; }
        if (settingsFor == null && keyCode == GLFW.GLFW_KEY_BACKSPACE && query.length() > 0) {
            query.setLength(hasControlDown() ? 0 : query.length() - 1);
            refreshList();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_F && hasControlDown()) { query.setLength(0); refreshList(); return true; }
        if (settingsFor == null && !shown.isEmpty()) {
            int f = focus;
            switch (keyCode) {
                case GLFW.GLFW_KEY_RIGHT -> f = f < 0 ? 0 : Math.min(shown.size() - 1, f + 1);
                case GLFW.GLFW_KEY_LEFT -> f = f < 0 ? 0 : Math.max(0, f - 1);
                case GLFW.GLFW_KEY_DOWN -> f = f < 0 ? 0 : Math.min(shown.size() - 1, f + cols);
                case GLFW.GLFW_KEY_UP -> f = f < 0 ? 0 : Math.max(0, f - cols);
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                    if (f >= 0 && f < shown.size()) { shown.get(f).toggle(); click(); }
                    return true;
                }
                default -> { }
            }
            if (f != focus) { focus = f; ensureVisible(f); return true; }
        }
        if (settingsFor == null && keyCode == GLFW.GLFW_KEY_TAB) {
            Category[] cats = Category.values();
            int i = (category.ordinal() + (hasShiftDown() ? cats.length - 1 : 1)) % cats.length;
            category = lastCategory = cats[i];
            query.setLength(0);
            scroll = scrollTarget = 0;
            focus = -1;
            refreshList();
            click();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** Opens on a given category (pause menu "Cosmetics" button). */
    public void showCategory(Category c) {
        if (c == null) return;
        category = lastCategory = c;
        query.setLength(0);
        scroll = scrollTarget = 0;
        focus = -1;
    }

    /** Scrolls so the focused tile is inside the content area. */
    private void ensureVisible(int i) {
        int y = gridY + (i / cols) * (tileH + gap);
        if (y - scrollTarget < contentY) scrollTarget = Math.max(0, y - contentY - 4);
        else if (y + tileH - scrollTarget > contentY + contentH) scrollTarget = Math.min(maxScroll, y + tileH - contentY - contentH + 4);
    }

    /** DevShots only: open a module's settings panel. */
    void devOpenSettings(String id) {
        Module m = reg.get(id);
        if (m != null && m.hasSettings()) settingsFor = m;
    }

    private void openHudEditor() {
        client.setScreen(new gg.pk.client.screen.HudEditorScreen(this));
    }

    private void click() {
        if (client != null) PkButton.playClick(client.getSoundManager());
    }

    @Override
    public void close() {
        if (closingAt != 0) return;
        if (PkConfig.get().reduceMotion) { finishClose(); return; }
        closingAt = Util.getMeasuringTimeMs();
    }

    private void finishClose() {
        PkConfig.save();
        if (client != null) client.setScreen(parent);
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }
}
