package gg.pk.client.screen;

import gg.pk.client.PkClient;
import gg.pk.client.config.PkConfig;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.theme.ThemeBackground;
import gg.pk.client.theme.ThemeBackground.Theme;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.PkToggle;
import gg.pk.client.ui.Round;
import gg.pk.client.util.Colors;
import gg.pk.client.util.Ease;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * PK Theme Store: every pixel theme as a live, animated tile. Picking one previews it everywhere at once (the
 * big preview, the screen behind the window and, with "Menu colours follow the theme", the menu colours);
 * Apply keeps it. Leaving without applying puts everything back.
 */
public class ThemeStoreScreen extends Screen {
    private final Screen parent;
    private Theme preview = ThemeBackground.current();
    private int scroll;
    private long openedAt;
    private int wx, wy, ww, wh, lx, ly, lw, pw, ph, rx, ry, rw, rh, listH;
    private final List<Tile> tiles = new ArrayList<>();

    public ThemeStoreScreen(Screen parent) {
        super(Text.literal("PK Themes"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        if (openedAt == 0) openedAt = System.currentTimeMillis();
        PkTheme.setPreview(preview);
        TextRenderer tr = textRenderer;
        ww = Math.min(width - 16, 520);
        wh = Math.min(height - 16, 310);
        wx = (width - ww) / 2;
        wy = (height - wh) / 2;

        MenuTabs.build(tr, this, parent, wx, wy, ww, "Themes").forEach(this::addDrawableChild);
        addDrawableChild(new PkButton(wx + ww - 20, wy + 6, 16, 16, "\u00d7", PkButton.Style.GHOST, this::close));

        int top = wy + 36, bottom = wy + wh - 8;
        lx = wx + 8;
        ly = top;
        lw = (int) ((ww - 16) * 0.56);
        int infoH = 58;
        pw = lw;
        ph = Math.min(pw * 9 / 16, bottom - top - infoH);
        rx = lx + lw + 8;
        ry = top;
        rw = wx + ww - 8 - rx;
        rh = bottom - top;

        // info + actions under the preview
        int ay = ly + ph + 34;
        boolean inUse = preview == ThemeBackground.current();
        String label = inUse ? "In use" : "Apply";
        int bw = PkFont.width(tr, "Apply") + 26;
        PkButton apply = new PkButton(lx, ay, bw, 18, label, inUse ? PkButton.Style.SECONDARY : PkButton.Style.PRIMARY, this::apply);
        apply.active = !inUse;
        addDrawableChild(apply);
        PkToggle colours = new PkToggle(lx + bw + 6, ay - 1, lw - bw - 6, 20, "Theme colours on menus", null,
                () -> PkConfig.get().themeColours, v -> { PkConfig.get().themeColours = v; PkConfig.save(); });
        colours.setTooltip(Tooltip.of(Text.literal("Buttons, tabs and panels take the theme's colours. Your own accent colour in Settings still wins.")));
        addDrawableChild(colours);

        // tiles
        tiles.clear();
        Theme[] all = Theme.values();
        int gap = 6, cols = rw >= 150 ? 2 : 1;
        int tw = (rw - 4 - (cols - 1) * gap) / cols, th = tw * 9 / 16 + 13;
        int rows = (all.length + cols - 1) / cols;
        listH = rows * (th + gap) - gap;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, listH - rh)));
        for (int i = 0; i < all.length; i++) {
            int x = rx + (i % cols) * (tw + gap), y = ry + (i / cols) * (th + gap) - scroll;
            Tile t = new Tile(x, y, tw, th, all[i]);
            t.visible = y + th > ry && y < ry + rh;
            tiles.add(t);
            addDrawableChild(t);
        }
    }

    private void apply() {
        PkConfig.get().menuTheme = preview.id;
        PkConfig.save();
        clearAndInit();
    }

    private void select(Theme t) {
        if (t == preview) return;
        preview = t;
        clearAndInit();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (mx >= rx && listH > rh) {
            scroll += (int) Math.round(-v * 24);
            clearAndInit();
            return true;
        }
        return super.mouseScrolled(mx, my, h, v);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        Theme[] all = Theme.values();
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_DOWN) {
            int d = (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_UP) ? -1 : 1;
            select(all[(preview.ordinal() + d + all.length) % all.length]);
            return true;
        }
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && preview != ThemeBackground.current()) { apply(); return true; }
        if (PkClient.menuKey != null && PkClient.menuKey.matchesKey(key, scan)) { close(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void removed() { PkTheme.setPreview(null); }

    @Override
    public void close() {
        PkTheme.setPreview(null);
        client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() { return true; }

    // ------------------------------------------------------------------ drawing

    private static void scene(DrawContext ctx, Theme t, int x, int y, int w, int h) {
        if (t == Theme.WORLD) {
            // a little pixel world in place of the panorama
            int p = Math.max(1, h / 40);
            ctx.fill(x, y, x + w, y + h, 0xFF7FB2E5);
            ctx.fill(x, y, x + w, y + h / 3, 0xFF6AA3DD);
            ctx.fill(x + w * 3 / 4, y + h / 7, x + w * 3 / 4 + p * 5, y + h / 7 + p * 5, 0xFFFFF2A8);
            int g = y + h * 2 / 3;
            for (int i = 0; i * p * 4 < w + p * 4; i++) {
                int bump = ((i * 7) % 3) * p;
                ctx.fill(x + i * p * 4, g - bump, x + i * p * 4 + p * 4, y + h, 0xFF8A5A35);
                ctx.fill(x + i * p * 4, g - bump, x + i * p * 4 + p * 4, g - bump + p * 2, 0xFF5D9B3A);
            }
            ctx.fill(x + w / 5, g - p * 9, x + w / 5 + p * 2, g, 0xFF6B4A2A);
            ctx.fill(x + w / 5 - p * 4, g - p * 15, x + w / 5 + p * 6, g - p * 8, 0xFF3F7F2C);
            return;
        }
        ThemeBackground.render(ctx, t, x, y, w, h, ThemeBackground.time());
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float p = PkConfig.get().reduceMotion ? 1f : Ease.progress(openedAt, 180);
        if (client.world == null) {
            if (preview == Theme.WORLD) {
                renderPanoramaBackground(ctx, delta);
                gg.pk.client.visual.PkBlur.behindMenu(ctx);
                ctx.fill(0, 0, width, height, Colors.withAlpha(PkTheme.background(), 0.55f));
            } else ThemeBackground.render(ctx, preview, 0, 0, width, height, ThemeBackground.time());
        } else {
            gg.pk.client.visual.PkBlur.behindMenu(ctx);
            ctx.fill(0, 0, width, height, Colors.withAlpha(0xFF000000, 0.35f * p));
        }
        TextRenderer tr = textRenderer;
        Round.fill(ctx, wx, wy, ww, wh, 7, Colors.withAlpha(PkTheme.background(), 0.95f));
        Round.outline(ctx, wx, wy, ww, wh, 7, PkTheme.border());
        PkDraw.mark(ctx, wx + 8, wy + 7, 14);
        PkFont.drawBlock(ctx, tr, "PK Client", wx + 26, wy + 11, 0xFFF3F1EE);
        ctx.fill(wx + 1, wy + 27, wx + ww - 1, wy + 28, PkTheme.border());

        // big live preview with a tiny mock menu on it, so you see the colours in use
        ctx.enableScissor(lx, ly, lx + pw, ly + ph);
        scene(ctx, preview, lx, ly, pw, ph);
        int accent = PkTheme.accent();
        int mw = Math.min(110, pw / 3), mh = Math.min(64, ph - 20);
        int mx = lx + 10, my = ly + ph - mh - 10;
        if (mh > 36) {
            Round.fill(ctx, mx, my, mw, mh, 4, Colors.withAlpha(PkTheme.background(), 0.92f));
            Round.outline(ctx, mx, my, mw, mh, 4, PkTheme.border());
            PkFont.drawBlock(ctx, tr, "Play", mx + 8, my + 8, 0xFFF3F1EE);
            ctx.fill(mx + 8, my + 18, mx + 8 + PkFont.blockWidth(tr, "Play"), my + 20, accent);
            Round.fill(ctx, mx + 8, my + mh - 20, mw - 16, 12, 3, accent);
            String l = "Launch";
            PkFont.drawBlock(ctx, tr, l, mx + (mw - PkFont.blockWidth(tr, l)) / 2, my + mh - 17, PkTheme.onAccent());
            Round.fill(ctx, mx + 8, my + 26, mw / 2, 4, 2, PkTheme.panelRaised());
        }
        ctx.disableScissor();
        Round.outline(ctx, lx, ly, pw, ph, 4, PkTheme.border());

        // name, group and palette
        int ty = ly + ph + 7;
        String group = preview.group;
        int gw = PkFont.blockWidth(tr, group) + 10;
        int sw = 9, palW = sw * 2 + 3;
        PkFont.drawBold(ctx, tr, PkDraw.ellipsize(tr, preview.title, lw - gw - palW - 14), lx, ty, 0xFFF3F1EE);
        int gx = lx + Math.min(PkFont.boldWidth(tr, preview.title), lw - gw - palW - 14) + 6;
        Round.fill(ctx, gx, ty - 1, gw, 11, 3, PkTheme.panelRaised());
        PkFont.drawBlock(ctx, tr, group, gx + 5, ty + 1, PkTheme.muted());
        int px0 = lx + lw - palW;
        Round.fill(ctx, px0, ty - 1, sw, sw + 1, 2, preview.accent);
        Round.fill(ctx, px0 + sw + 3, ty - 1, sw, sw + 1, 2, preview.background);
        Round.outline(ctx, px0 + sw + 3, ty - 1, sw, sw + 1, 2, PkTheme.border());
        String about = PkConfig.get().reduceMotion ? preview.about + ". Still while Reduce motion is on." : preview.about + ".";
        PkDraw.textFit(ctx, tr, about, lx, ty + 13, lw, PkTheme.muted());

        // list header line and scrollbar
        if (listH > rh) {
            int barH = Math.max(16, rh * rh / listH);
            int barY = ry + (int) ((rh - barH) * (scroll / (double) (listH - rh)));
            Round.fill(ctx, wx + ww - 5, barY, 2, barH, 1, PkTheme.border());
        }
    }

    /** One theme as a live tile. */
    private final class Tile extends PressableWidget {
        private final Theme t;
        private float hover;
        private long last = System.currentTimeMillis();

        Tile(int x, int y, int w, int h, Theme t) {
            super(x, y, w, h, Text.literal(t.title));
            this.t = t;
        }

        @Override
        public void onPress() { select(t); }

        @Override
        public void onClick(double mx, double my) {
            if (my < ry || my > ry + rh) return;
            onPress();
        }

        @Override
        public void playDownSound(SoundManager sm) { PkButton.playClick(sm); }

        @Override
        protected void renderWidget(DrawContext ctx, int mx, int my, float d) {
            long now = System.currentTimeMillis();
            boolean hot = (isHovered() && my >= ry && my <= ry + rh) || isFocused();
            hover = Ease.approach(hover, hot ? 1f : 0f, now - last, 120f);
            last = now;
            TextRenderer tr = textRenderer;
            int x = getX(), y = getY(), w = getWidth(), sh = getHeight() - 13;
            ctx.enableScissor(rx - 2, ry, rx + rw + 2, ry + rh);
            ctx.enableScissor(Math.max(x, rx), Math.max(y, ry), x + w, Math.min(y + sh, ry + rh));
            scene(ctx, t, x, y, w, sh);
            ctx.disableScissor();
            boolean sel = t == preview, used = t == ThemeBackground.current();
            int ring = sel ? PkTheme.accent() : Colors.mix(PkTheme.border(), 0xFF6B6F78, hover);
            Round.outline(ctx, x, y, w, sh, 3, ring);
            if (sel) Round.outline(ctx, x + 1, y + 1, w - 2, sh - 2, 2, ring);
            if (used) {
                String u = "In use";
                int uw = PkFont.blockWidth(tr, u) + 6;
                Round.fill(ctx, x + 4, y + 4, uw, 10, 2, PkTheme.accent());
                PkFont.drawBlock(ctx, tr, u, x + 7, y + 6, PkTheme.onAccent());
            }
            // the theme's own colour as a little tab, then its name
            ctx.fill(x + 1, y + sh + 4, x + 4, y + sh + 11, t.accent);
            PkDraw.textFit(ctx, tr, t.title, x + 7, y + sh + 4, w - 8, sel ? 0xFFF3F1EE : PkTheme.muted());
            ctx.disableScissor();
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder b) { appendDefaultNarrations(b); }
    }
}
