package gg.pk.client.screen;

import gg.pk.client.PkClient;
import gg.pk.client.config.PkConfig;
import gg.pk.client.install.ModrinthInstaller;
import gg.pk.client.mods.Modules;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.theme.ThemeBackground;
import gg.pk.client.ui.Icons;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.Round;
import gg.pk.client.util.Colors;
import gg.pk.client.util.Ease;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * PK Menu, mods tab: every feature as a card with its icon, an Options button and an Enabled / Disabled bar,
 * filtered by category or search. Same idea as the Lunar and Feather mod menus, in PK's own colours and fonts.
 */
public class PkModsScreen extends Screen {
    private static Modules.Category lastCategory = Modules.Category.ALL;
    private static String lastQuery = "";

    private final Screen parent;
    private Modules.Category category = lastCategory;
    private String query = lastQuery;
    private int scroll;
    private long openedAt;
    private boolean searchFocused;
    private TextFieldWidget search;

    private int wx, wy, ww, wh, gx, gy, gw, gh, contentH;
    private final List<Card> cards = new ArrayList<>();

    public PkModsScreen(Screen parent) {
        super(Text.literal("PK Menu"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        if (openedAt == 0) openedAt = System.currentTimeMillis();
        ww = Math.min(this.width - 16, 480);
        wh = Math.min(this.height - 16, 300);
        wx = (this.width - ww) / 2;
        wy = (this.height - wh) / 2;
        TextRenderer tr = this.textRenderer;

        // tabs
        String[] tabs = {"Mods", "Skins", "Store", "Settings"};
        int tw = 0;
        for (String t : tabs) tw += PkFont.blockWidth(tr, t) + 16;
        int tx = wx + (ww - tw) / 2;
        if (tx < wx + 92) tx = wx + 92;
        for (String t : tabs) {
            int w = PkFont.blockWidth(tr, t) + 16;
            addDrawableChild(new Tab(tx, wy + 4, w, 20, t));
            tx += w;
        }
        if (client != null && client.player != null) {
            int ew = PkFont.width(tr, "Edit HUD") + 16;
            if (tx + 4 < wx + ww - 24 - ew) {
                addDrawableChild(new PkButton(wx + ww - 24 - ew, wy + 6, ew, 16, "Edit HUD", PkButton.Style.SECONDARY,
                        () -> client.setScreen(new HudEditorScreen(this))));
            }
        }
        PkButton close = new PkButton(wx + ww - 20, wy + 6, 16, 16, "\u00d7", PkButton.Style.GHOST, this::close);
        addDrawableChild(close);

        // category pills
        int px = wx + 8, py = wy + 32;
        int searchW = Math.min(130, ww / 3);
        for (Modules.Category c : Modules.Category.values()) {
            int w = PkFont.blockWidth(tr, c.title) + 12;
            if (px + w > wx + ww - 8 - searchW - 6) break;
            addDrawableChild(new Pill(px, py, w, 15, c));
            px += w + 4;
        }
        search = new TextFieldWidget(tr, wx + ww - 8 - searchW + 15, py + 4, searchW - 19, 10, Text.literal("Search mods"));
        search.setDrawsBackground(false);
        search.setMaxLength(32);
        search.setPlaceholder(Text.literal("Search").withColor(PkTheme.muted()));
        search.setText(query);
        search.setChangedListener(q -> {
            if (!q.equals(query)) { query = q; lastQuery = q; scroll = 0; searchFocused = true; clearAndInit(); }
        });
        addDrawableChild(search);
        if (searchFocused) { setFocused(search); search.setFocused(true); }

        // grid
        gx = wx + 8;
        gy = wy + 54;
        gw = ww - 16;
        gh = wy + wh - 8 - gy;
        cards.clear();
        List<Modules.Module> list = new ArrayList<>();
        String q = query.trim().toLowerCase(Locale.ROOT);
        for (Modules.Module m : Modules.all()) {
            if (category == Modules.Category.INSTALL ? m.category() != Modules.Category.INSTALL
                    : category != Modules.Category.ALL && m.category() != category) continue;
            if (!q.isEmpty() && !(m.name().toLowerCase(Locale.ROOT).contains(q) || m.about().toLowerCase(Locale.ROOT).contains(q))) continue;
            list.add(m);
        }
        int minW = 88, gap = 6;
        int cols = Math.max(1, (gw + gap) / (minW + gap));
        int cw = (gw - (cols - 1) * gap) / cols;
        int ch = 84;
        int rows = (list.size() + cols - 1) / cols;
        contentH = rows * (ch + gap) - gap;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentH - gh)));
        for (int i = 0; i < list.size(); i++) {
            int col = i % cols, row = i / cols;
            Card c = new Card(gx + col * (cw + gap), gy + row * (ch + gap) - scroll, cw, ch, list.get(i));
            c.visible = c.getY() + ch > gy && c.getY() < gy + gh;
            cards.add(c);
            addDrawableChild(c);
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (contentH > gh) {
            scroll += (int) Math.round(-v * 24);
            clearAndInit();
            return true;
        }
        return super.mouseScrolled(mx, my, h, v);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean typing = search != null && search.isFocused();
        if (!typing && PkClient.menuKey != null && PkClient.menuKey.matchesKey(keyCode, scanCode)) { close(); return true; }
        if (typing && keyCode == GLFW.GLFW_KEY_ESCAPE && !query.isEmpty()) { search.setText(""); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        boolean r = super.mouseClicked(mx, my, button);
        searchFocused = search != null && search.isFocused();
        return r;
    }

    @Override
    public void tick() {
        for (Card c : cards) c.tick();
    }

    @Override
    public void close() { client.setScreen(parent); }

    @Override
    public boolean shouldPause() { return true; }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float p = PkConfig.get().reduceMotion ? 1f : Ease.progress(openedAt, 180);
        if (client.world == null) {
            if (ThemeBackground.current() == ThemeBackground.Theme.WORLD) {
                this.renderPanoramaBackground(ctx, delta);
                this.applyBlur();
                ctx.fill(0, 0, this.width, this.height, Colors.withAlpha(PkTheme.background(), 0.55f));
            } else ThemeBackground.render(ctx, ThemeBackground.current(), 0, 0, this.width, this.height, ThemeBackground.time());
        } else {
            this.applyBlur();
            ctx.fill(0, 0, this.width, this.height, Colors.withAlpha(0xFF000000, 0.35f * p));
        }
        TextRenderer tr = this.textRenderer;
        Round.fill(ctx, wx, wy, ww, wh, 7, Colors.withAlpha(PkTheme.background(), 0.94f));
        Round.outline(ctx, wx, wy, ww, wh, 7, PkTheme.border());
        PkDraw.mark(ctx, wx + 8, wy + 7, 14);
        PkFont.drawBlock(ctx, tr, "PK Client", wx + 26, wy + 11, 0xFFF3F1EE);
        ctx.fill(wx + 1, wy + 27, wx + ww - 1, wy + 28, PkTheme.border());
        // search box
        int searchW = Math.min(130, ww / 3);
        int sx = wx + ww - 8 - searchW, sy = wy + 32;
        Round.fill(ctx, sx, sy, searchW, 15, 4, PkTheme.panel());
        Round.outline(ctx, sx, sy, searchW, 15, 4, search != null && search.isFocused() ? PkTheme.accent() : PkTheme.border());
        PkDraw.icon(ctx, Icons.SEARCH, sx + 4, sy + 3, 9, PkTheme.muted());
        if (cards.isEmpty()) {
            String t = query.isBlank() ? "Nothing here yet." : "No mods match \u201c" + query.trim() + "\u201d.";
            PkFont.draw(ctx, tr, t, wx + (ww - PkFont.width(tr, t)) / 2, gy + 30, PkTheme.muted());
        }
        // scrollbar
        if (contentH > gh) {
            int barH = Math.max(16, gh * gh / contentH);
            int barY = gy + (int) ((gh - barH) * (scroll / (double) (contentH - gh)));
            Round.fill(ctx, wx + ww - 5, barY, 2, barH, 1, PkTheme.border());
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        // cards are clipped to the grid area; everything else draws normally
        super.render(ctx, mouseX, mouseY, delta);
    }

    // ------------------------------------------------------------------ widgets

    private final class Tab extends PressableWidget {
        Tab(int x, int y, int w, int h, String label) { super(x, y, w, h, Text.literal(label)); }

        boolean selected() { return getMessage().getString().equals("Mods"); }

        @Override
        public void onPress() {
            switch (getMessage().getString()) {
                case "Skins" -> client.setScreen(new PkMenuScreen(PkModsScreen.this, PkMenuScreen.Page.SKINS));
                case "Store" -> client.setScreen(new PkMenuScreen(PkModsScreen.this, PkMenuScreen.Page.PACKS));
                case "Settings" -> client.setScreen(new PkMenuScreen(PkModsScreen.this, PkMenuScreen.Page.HOME));
                default -> { }
            }
        }

        @Override
        public void playDownSound(SoundManager sm) { PkButton.playClick(sm); }

        @Override
        protected void renderWidget(DrawContext ctx, int mx, int my, float d) {
            TextRenderer tr = textRenderer;
            String l = getMessage().getString();
            int c = selected() ? 0xFFF3F1EE : (isHovered() || isFocused() ? 0xFFD6D7DA : PkTheme.muted());
            int lw = PkFont.blockWidth(tr, l);
            PkFont.drawBlock(ctx, tr, l, getX() + (getWidth() - lw) / 2, getY() + 7, c);
            if (selected()) ctx.fill(getX() + 6, getY() + getHeight() + 1, getX() + getWidth() - 6, getY() + getHeight() + 3, PkTheme.accent());
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder b) { appendDefaultNarrations(b); }
    }

    private final class Pill extends PressableWidget {
        private final Modules.Category cat;

        Pill(int x, int y, int w, int h, Modules.Category cat) { super(x, y, w, h, Text.literal(cat.title)); this.cat = cat; }

        @Override
        public void onPress() { category = cat; lastCategory = cat; scroll = 0; clearAndInit(); }

        @Override
        public void playDownSound(SoundManager sm) { PkButton.playClick(sm); }

        @Override
        protected void renderWidget(DrawContext ctx, int mx, int my, float d) {
            boolean sel = category == cat;
            int fill = sel ? PkTheme.accent() : (isHovered() || isFocused() ? PkTheme.panelRaised() : PkTheme.panel());
            Round.fill(ctx, getX(), getY(), getWidth(), getHeight(), 4, fill);
            int lw = PkFont.blockWidth(textRenderer, cat.title);
            PkFont.drawBlock(ctx, textRenderer, cat.title, getX() + (getWidth() - lw) / 2, getY() + 4, sel ? PkTheme.onAccent() : 0xFFD6D7DA);
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder b) { appendDefaultNarrations(b); }
    }

    /** One mod: icon, name, Options, and the Enabled / Disabled (or Install) bar. */
    private final class Card extends PressableWidget {
        private final Modules.Module m;
        private float hover;
        private long last = System.currentTimeMillis();
        private boolean wasRunning;

        Card(int x, int y, int w, int h, Modules.Module m) {
            super(x, y, w, h, Text.literal(m.name()));
            this.m = m;
            setTooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.literal(m.about())));
        }

        void tick() {
            if (!m.installable()) return;
            ModrinthInstaller i = Modules.installer(m);
            if (i.isRunning()) wasRunning = true;
            else if (wasRunning) { wasRunning = false; }
        }

        private int barY() { return getY() + getHeight() - 18; }
        private int optY() { return getY() + getHeight() - 34; }

        @Override
        public void onClick(double mx, double my) {
            if (my < gy || my > gy + gh) return;
            if (my >= optY() && my < optY() + 13 && m.options() != null) {
                client.setScreen(new PkMenuScreen(PkModsScreen.this, m.options()));
                return;
            }
            onPress();
        }

        @Override
        public void onPress() {
            if (m.installable()) {
                if (m.installed()) {
                    if (m.options() != null) client.setScreen(new PkMenuScreen(PkModsScreen.this, m.options()));
                    return;
                }
                ModrinthInstaller i = Modules.installer(m);
                if (i.isFinished() && !i.anyFailed()) { client.scheduleStop(); return; }
                if (!i.isRunning()) i.start();
                return;
            }
            m.set().accept(!m.get().getAsBoolean());
        }

        @Override
        public void playDownSound(SoundManager sm) { PkButton.playClick(sm); }

        @Override
        public void renderWidget(DrawContext ctx, int mx, int my, float d) {
            long now = System.currentTimeMillis();
            boolean hot = (isHovered() && my >= gy && my <= gy + gh) || isFocused();
            hover = Ease.approach(hover, hot ? 1f : 0f, now - last, 120f);
            last = now;
            ctx.enableScissor(gx - 2, gy, gx + gw + 2, gy + gh);
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            TextRenderer tr = textRenderer;
            Round.fill(ctx, x, y, w, h, 5, Colors.mix(PkTheme.panel(), PkTheme.panelRaised(), hover));
            Round.outline(ctx, x, y, w, h, 5, isFocused() ? PkTheme.accent() : PkTheme.border());
            if (m.isNew()) {
                int nw = PkFont.blockWidth(tr, "New") + 6;
                Round.fill(ctx, x + 4, y + 4, nw, 11, 2, PkTheme.accent());
                PkFont.drawBlock(ctx, tr, "New", x + 7, y + 6, PkTheme.onAccent());
            }
            boolean on = m.installable() ? m.installed() : m.get().getAsBoolean();
            PkDraw.icon(ctx, m.icon(), x + (w - 18) / 2, y + 9, 18, on ? 0xFFF3F1EE : 0xFFB4B8C0);
            String name = PkDraw.ellipsize(tr, m.name(), w - 8);
            PkFont.drawBold(ctx, tr, name, x + (w - PkFont.boldWidth(tr, name)) / 2, y + 31, 0xFFF3F1EE);

            // options
            int oy = optY();
            if (m.options() != null) {
                boolean oh = isHovered() && my >= oy && my < oy + 13;
                Round.fill(ctx, x + 6, oy, w - 12, 13, 3, oh ? Colors.lighten(PkTheme.panelRaised(), 10) : PkTheme.panelRaised());
                int lw = PkFont.blockWidth(tr, "Options");
                PkFont.drawBlock(ctx, tr, "Options", x + (w - lw) / 2, oy + 3, 0xFFD6D7DA);
            }
            // bar
            int by = barY();
            String label;
            int fill, text;
            float progress = -1f;
            if (m.installable()) {
                ModrinthInstaller i = Modules.installer(m);
                if (m.installed()) { label = "Installed"; fill = PkTheme.accent(); text = PkTheme.onAccent(); }
                else if (i.isRunning()) {
                    label = "Installing"; fill = PkTheme.panelRaised(); text = 0xFFF3F1EE;
                    long b = 0, t = 0;
                    for (ModrinthInstaller.Step s : i.steps()) { b += s.bytes; t += s.total; }
                    progress = t > 0 ? Math.min(1f, b / (float) t) : 0f;
                } else if (i.isFinished() && !i.anyFailed()) { label = "Restart"; fill = PkTheme.accent(); text = PkTheme.onAccent(); }
                else if (i.anyFailed()) { label = "Try again"; fill = PkTheme.panelRaised(); text = 0xFFFF6B73; }
                else { label = "Install"; fill = Colors.withAlpha(PkTheme.accent(), 0.18f); text = Colors.lighten(PkTheme.accent(), 30); }
            } else {
                label = on ? "Enabled" : "Disabled";
                fill = on ? PkTheme.accent() : PkTheme.panelRaised();
                text = on ? PkTheme.onAccent() : PkTheme.muted();
            }
            Round.fill(ctx, x + 6, by, w - 12, 13, 3, fill);
            if (progress >= 0) Round.fill(ctx, x + 6, by, Math.max(6, (w - 12) * progress), 13, 3, PkTheme.accent());
            int lw = PkFont.blockWidth(tr, label);
            PkFont.drawBlock(ctx, tr, label, x + (w - lw) / 2, by + 3, text);
            ctx.disableScissor();
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder b) { appendDefaultNarrations(b); }
    }
}
