package gg.pk.client.screen;

import gg.pk.client.config.PkConfig;
import gg.pk.client.mixin.GameMenuInvoker;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.BlockButton;
import gg.pk.client.ui.GlassButton;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.PkFont;
import gg.pk.client.theme.ThemeBackground;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.OpenToLanScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.StatsScreen;
import net.minecraft.client.gui.screen.advancement.AdvancementsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.text.Text;

/** PK pause menu: dimmed game behind, one clean column of actions plus PK tools on the right. */
public class PkPauseScreen extends Screen {
    private final GameMenuScreen vanilla = new GameMenuScreen(true);

    private long openedAt;

    public PkPauseScreen() { super(Text.literal("Paused")); }

    /** Pure layout rule: width of the main column for a given screen width. */
    public static int columnWidth(int screenWidth) { return Math.max(120, Math.min(180, screenWidth - 40)); }

    @Override
    protected void init() {
        if (openedAt == 0) openedAt = System.currentTimeMillis();
        vanilla.init(client, width, height);
        int w = columnWidth(width);
        boolean tools = width >= 2 * w + 40;
        int x = tools ? (width - (2 * w + 20)) / 2 : (width - w) / 2;
        int rows = 6, gap = 3;
        int bh = Math.max(14, Math.min(20, (height - 80 - 28) / rows - gap));
        int total = 28 + rows * (bh + gap);
        int y = Math.max(40, (height - total) / 2 + 12);
        addDrawableChild(new BlockButton(x, y, w, 24, "BACK TO GAME", BlockButton.Kind.LAUNCH, () -> client.setScreen(null)));
        y += 28;
        addDrawableChild(new GlassButton(x, y, w, bh, "Options", () -> client.setScreen(new OptionsScreen(this, client.options))));
        y += bh + gap;
        addDrawableChild(new GlassButton(x, y, w, bh, "Advancements", () -> {
            if (client.player != null) client.setScreen(new AdvancementsScreen(client.player.networkHandler.getAdvancementHandler(), this));
        }));
        y += bh + gap;
        addDrawableChild(new GlassButton(x, y, w, bh, "Statistics", () -> {
            if (client.player != null) client.setScreen(new StatsScreen(this, client.player.getStatHandler()));
        }));
        y += bh + gap;
        GlassButton lan = new GlassButton(x, y, w, bh, "Open to LAN", () -> client.setScreen(new OpenToLanScreen(this)));
        lan.active = client.isIntegratedServerRunning() && !client.getServer().isRemote();
        addDrawableChild(lan);
        y += bh + gap;
        addDrawableChild(new GlassButton(x, y, w, bh, "PK Menu", () -> client.setScreen(new PkModsScreen(this))).primary());
        y += bh + gap;
        boolean single = client.isInSingleplayer();
        addDrawableChild(new GlassButton(x, y, w, bh, single ? "Save and quit" : "Disconnect", () -> ((GameMenuInvoker) vanilla).pk$disconnect()));
        if (tools) {
            int tx = x + w + 20, ty = y - 4 * (bh + gap) - 4;
            addDrawableChild(new GlassButton(tx, ty, w, bh, "Waypoints", () -> client.setScreen(new WaypointsScreen(this))));
            addDrawableChild(new GlassButton(tx, ty + bh + gap, w, bh, "Screenshots", () -> client.setScreen(new ScreenshotsScreen(this))));
            addDrawableChild(new GlassButton(tx, ty + 2 * (bh + gap), w, bh, "Chat tweaks", () -> client.setScreen(new ChatTweaksScreen(this))));
            addDrawableChild(new GlassButton(tx, ty + 3 * (bh + gap), w, bh, "HUD editor", () -> client.setScreen(new HudEditorScreen(this))));
            addDrawableChild(new GlassButton(tx, ty + 4 * (bh + gap), w, bh, "Cosmetics", () -> {
                gg.pk.client.menu.PkMenuOverlay o = new gg.pk.client.menu.PkMenuOverlay(this);
                o.showCategory(gg.pk.client.menu.ModuleRegistry.Category.COSMETICS);
                client.setScreen(o);
            }));
        }
    }

    /**
     * Screen.render already calls renderBackground once; the old version also called it from render, so the dim was
     * drawn twice (too dark). Now: one soft PK blur of the game, one even dim that fades in.
     */
    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        float p = PkConfig.get().reduceMotion ? 1f : gg.pk.client.util.Ease.progress(openedAt, 220);
        boolean blurred = gg.pk.client.visual.PkBlur.behindMenu(ctx);
        ctx.fill(0, 0, width, height, gg.pk.client.util.Colors.withAlpha(0xFF0B0C10, (blurred ? 0.45f : 0.68f) * p));
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        float p = PkConfig.get().reduceMotion ? 1f : gg.pk.client.util.Ease.progress(openedAt, 260);
        int w = columnWidth(width);
        int x = width >= 2 * w + 40 ? (width - (2 * w + 20)) / 2 : (width - w) / 2;
        // background + buttons slide up a few pixels as the menu opens
        ctx.getMatrices().push();
        ctx.getMatrices().translate(0, Math.round((1f - p) * 8f), 0);
        super.render(ctx, mx, my, delta);
        ctx.getMatrices().pop();
        PkDraw.text(ctx, textRenderer, "PAUSED", x, 12, PkTheme.text());
        String where = client.isInSingleplayer() ? "Singleplayer" : (client.getCurrentServerEntry() != null ? gg.pk.client.streamer.StreamerText.server(client.getCurrentServerEntry().address) : "Multiplayer");
        PkDraw.text(ctx, textRenderer, where, x, 24, PkTheme.muted());
        ctx.fill(x, 36, x + 24, 37, PkTheme.accent());
    }

    @Override
    public boolean shouldPause() { return true; }
}
