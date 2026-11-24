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

    public PkPauseScreen() { super(Text.literal("Paused")); }

    /** Pure layout rule: width of the main column for a given screen width. */
    public static int columnWidth(int screenWidth) { return Math.max(120, Math.min(180, screenWidth - 40)); }

    @Override
    protected void init() {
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
        }
    }

    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        ctx.fill(0, 0, width, height, 0xB0101114);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        renderBackground(ctx, mx, my, delta);
        int w = columnWidth(width);
        int x = width >= 2 * w + 40 ? (width - (2 * w + 20)) / 2 : (width - w) / 2;
        PkDraw.text(ctx, textRenderer, "PAUSED", x, 12, PkTheme.accent());
        PkDraw.text(ctx, textRenderer, client.isInSingleplayer() ? "Singleplayer" : "Multiplayer", x, 24, PkTheme.muted());
        super.render(ctx, mx, my, delta);
    }

    @Override
    public boolean shouldPause() { return true; }
}
