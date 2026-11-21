package gg.pk.client.screen;

import gg.pk.client.PkClient;
import gg.pk.client.bridge.BridgeMessages;
import gg.pk.client.config.PkConfig;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.GlassButton;
import gg.pk.client.ui.Icons;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.Round;
import gg.pk.client.ui.SkinView;
import gg.pk.client.util.Colors;
import gg.pk.client.util.Ease;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerWarningScreen;
import net.minecraft.client.gui.screen.option.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;

/**
 * The PK main menu. Minimal: the Minecraft world full screen, the PK logo in the middle, a few rounded see-through
 * buttons, your account top-left, coins and shortcuts top-right. Every vanilla function stays reachable
 * (Singleplayer, Multiplayer, Realms, Options, Language, Accessibility, Quit). Classic title screen is in Settings.
 */
public class PkTitleScreen extends Screen {
    private static volatile String lastWorldName;
    private static volatile String lastWorldDisplay;
    private static volatile boolean worldsRequested;

    private long openedAt;
    private int logoY, stackY;

    public PkTitleScreen() {
        super(Text.literal("PK Client"));
    }

    @Override
    protected void init() {
        if (openedAt == 0) openedAt = System.currentTimeMillis();
        if (!worldsRequested) loadLastWorld();

        int cx = this.width / 2;
        int bw = Math.min(224, this.width - 40);
        int bh = this.height < 260 ? 20 : 22;
        int gap = 5;
        boolean hasContinue = lastWorldName != null;
        boolean showLogo = this.height >= 200;
        int logoH = showLogo ? 66 : 0;
        int stackH = (hasContinue ? bh + gap : 0) + 3 * bh + 2 * gap;
        int blockH = logoH + stackH;
        int top = Math.max(26, (this.height - blockH) / 2 - 4);
        logoY = top;
        stackY = top + logoH;
        int x = cx - bw / 2, y = stackY;

        if (hasContinue) {
            String world = lastWorldName;
            addDrawableChild(new GlassButton(x, y, bw, bh, "Continue",
                    () -> client.createIntegratedServerLoader().start(world, () -> client.setScreen(this)))
                    .primary().icon(Icons.PLAY).detail(lastWorldDisplay));
            y += bh + gap;
        }
        GlassButton sp = new GlassButton(x, y, bw, bh, "Singleplayer", () -> client.setScreen(new SelectWorldScreen(this)));
        if (!hasContinue) sp.primary();
        addDrawableChild(sp);
        y += bh + gap;
        GlassButton mp = addDrawableChild(new GlassButton(x, y, bw, bh, "Multiplayer", this::openMultiplayer));
        if (!client.isMultiplayerEnabled()) {
            mp.active = false;
            mp.setTooltip(Tooltip.of(Text.literal("Multiplayer is turned off for this account.")));
        }
        y += bh + gap;
        int third = (bw - 2 * gap) / 3;
        addDrawableChild(new GlassButton(x, y, third, bh, "Options",
                () -> client.setScreen(new OptionsScreen(this, client.options))).icon(Icons.SETTINGS));
        addDrawableChild(new GlassButton(x + third + gap, y, third, bh, "PK Menu",
                () -> client.setScreen(new PkMenuScreen(this))).icon(Icons.HOME));
        addDrawableChild(new GlassButton(x + bw - third, y, third, bh, "Quit", client::scheduleStop).icon(Icons.QUIT));

        // top-left: account
        addDrawableChild(new AccountChip(8, 7));

        // top-right: shortcuts (icon buttons with tooltips), coins drawn to their left
        int s = 18, ix = this.width - 8 - s;
        GlassButton realms = new GlassButton(ix, 7, s, s, "Realms", () -> client.setScreen(new RealmsMainScreen(this))).icon(Icons.FRIENDS).iconOnly();
        realms.active = client.isMultiplayerEnabled();
        addDrawableChild(realms);
        ix -= s + 4;
        addDrawableChild(new GlassButton(ix, 7, s, s, "Accessibility",
                () -> client.setScreen(new AccessibilityOptionsScreen(this, client.options))).sprite(Identifier.ofVanilla("icon/accessibility")).iconOnly());
        ix -= s + 4;
        addDrawableChild(new GlassButton(ix, 7, s, s, "Language",
                () -> client.setScreen(new LanguageOptionsScreen(this, client.options, client.getLanguageManager()))).sprite(Identifier.ofVanilla("icon/language")).iconOnly());
        ix -= s + 4;
        addDrawableChild(new GlassButton(ix, 7, s, s, "Skins",
                () -> client.setScreen(new PkMenuScreen(this, PkMenuScreen.Page.SKINS))).icon(Icons.SKINS).iconOnly());
        ix -= s + 4;
        addDrawableChild(new GlassButton(ix, 7, s, s, "Mods",
                () -> client.setScreen(new PkMenuScreen(this, PkMenuScreen.Page.MODS))).icon(Icons.MODS).iconOnly());
        coinsRight = ix - 6;
    }

    private int coinsRight;

    private void openMultiplayer() {
        client.setScreen(client.options.skipMultiplayerWarning ? new MultiplayerScreen(this) : new MultiplayerWarningScreen(this));
    }

    /** Finds the most recently played world off the main thread so Continue is one tap. */
    private void loadLastWorld() {
        worldsRequested = true;
        try {
            var list = client.getLevelStorage().getLevelList();
            if (list.isEmpty()) return;
            client.getLevelStorage().loadSummaries(list).thenAccept(summaries -> {
                var best = summaries.stream()
                        .filter(w -> !w.isLocked() && !w.isUnavailable() && w.isImmediatelyLoadable())
                        .max(java.util.Comparator.comparingLong(net.minecraft.world.level.storage.LevelSummary::getLastPlayed));
                best.ifPresent(w -> client.execute(() -> {
                    lastWorldName = w.getName();
                    lastWorldDisplay = w.getDisplayName();
                    if (client.currentScreen == this) clearAndInit();
                }));
            });
        } catch (Exception e) {
            PkClient.LOG.debug("Could not list worlds", e);
        }
    }

    /** Called after a world is left or deleted so Continue stays right. */
    public static void refreshWorlds() { worldsRequested = false; lastWorldName = null; }

    @Override
    public boolean shouldCloseOnEsc() { return false; }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (PkClient.menuKey != null && PkClient.menuKey.matchesKey(keyCode, scanCode)) {
            client.setScreen(new PkMenuScreen(this));
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // ----- drawing -----

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (PkConfig.get().worldBackground) {
            this.renderPanoramaBackground(ctx, delta);   // the slowly turning Minecraft world
            this.applyBlur();
            ctx.fill(0, 0, this.width, this.height, Colors.withAlpha(0xFF0B0C0E, 0.38f));
        } else {
            ctx.fill(0, 0, this.width, this.height, PkTheme.background());
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        TextRenderer tr = this.textRenderer;
        float in = PkConfig.get().reduceMotion ? 1f : Ease.outCubic(Math.min(1f, (System.currentTimeMillis() - openedAt) / 450f));

        // logo: mark + wordmark, centred
        if (this.height >= 200) {
            int cx = this.width / 2;
            int alpha = (int) (255 * in);
            int lift = Math.round((1 - in) * 6);
            int mark = 30;
            float scale = 2.0f;
            int wordW = (int) (PkFont.boldWidth(tr, "PK CLIENT") * scale);
            int rowW = mark + 8 + wordW;
            int lx = cx - rowW / 2, ly = logoY + 6 + lift;
            PkDraw.mark(ctx, lx, ly, mark);
            PkFont.drawBoldScaled(ctx, tr, "PK CLIENT", lx + mark + 8, ly + (mark - 9 * scale) / 2f + 1, scale, (alpha << 24) | 0xFFFFFF);
            String sub = "Minecraft " + PkClient.mcVersion();
            PkFont.draw(ctx, tr, sub, cx - PkFont.width(tr, sub) / 2, ly + mark + 6, Colors.withAlpha(0xFFFFFFFF, 0.55f * in));
        }

        // coins pill (real balance only; "PK Coins" when the launcher has not sent one)
        coinPill(ctx, tr, coinsRight, 7, 18);

        // bottom corners
        String left = "PK Client " + PkClient.version();
        PkFont.draw(ctx, tr, left, 8, this.height - 14, Colors.withAlpha(0xFFFFFFFF, 0.45f));
        String right = "Copyright Mojang AB. Do not distribute!";
        if (PkFont.width(tr, right) + PkFont.width(tr, left) + 40 < this.width) {
            PkFont.draw(ctx, tr, right, this.width - 8 - PkFont.width(tr, right), this.height - 14, Colors.withAlpha(0xFFFFFFFF, 0.45f));
        }

        // latest PK news, small and out of the way, only when the launcher sent some
        List<BridgeMessages.NewsItem> news = PkClient.news();
        if (!news.isEmpty() && this.width >= 520) {
            int w = 150, h = 34, x = this.width - 8 - w, y = this.height - 22 - h;
            Round.fill(ctx, x, y, w, h, 5, Colors.withAlpha(0xFF0E0F12, 0.5f));
            PkFont.draw(ctx, tr, "PK News", x + 8, y + 6, PkTheme.accent());
            PkFont.draw(ctx, tr, PkDraw.ellipsize(tr, news.get(0).title(), w - 16), x + 8, y + 19, 0xFFFFFFFF);
        }
    }

    private static void coinPill(DrawContext ctx, TextRenderer tr, int right, int y, int h) {
        boolean known = PkClient.coins() != null;
        String t = PkClient.coinsText();
        int w = 8 + 10 + 5 + PkFont.width(tr, t) + 9;
        int x = right - w;
        Round.fill(ctx, x, y, w, h, h / 2f, Colors.withAlpha(0xFF0E0F12, 0.42f));
        Round.outline(ctx, x, y, w, h, h / 2f, Colors.withAlpha(0xFFFFFFFF, 0.10f));
        PkDraw.icon(ctx, Icons.COIN, x + 8, y + (h - 10) / 2, 10, known ? 0xFFF5B700 : 0xFFB4B8C0);
        PkFont.draw(ctx, tr, t, x + 23, y + (h - 9) / 2, known ? 0xFFFFFFFF : 0xFFB4B8C0);
    }

    /** Face + name; opens Accounts. */
    private final class AccountChip extends PressableWidget {
        private float hover;
        private long last = System.currentTimeMillis();

        AccountChip(int x, int y) {
            super(x, y, 0, 18, Text.literal("Account"));
            setWidth(8 + 12 + 6 + PkFont.width(textRenderer, name()) + 10);
            setTooltip(Tooltip.of(Text.literal("Accounts")));
        }

        private String name() {
            String n = SkinView.launcherName();
            return n != null ? n : client.getSession().getUsername();
        }

        @Override
        public void onPress() { client.setScreen(new PkMenuScreen(PkTitleScreen.this, PkMenuScreen.Page.ACCOUNTS)); }

        @Override
        public void playDownSound(SoundManager sm) { PkButton.playClick(sm); }

        @Override
        protected void renderWidget(DrawContext ctx, int mx, int my, float d) {
            long now = System.currentTimeMillis();
            hover = Ease.approach(hover, (isHovered() || isFocused()) ? 1f : 0f, now - last, 140f);
            last = now;
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            Round.fill(ctx, x, y, w, h, h / 2f, Colors.withAlpha(0xFF0E0F12, 0.42f + 0.18f * hover));
            Round.outline(ctx, x, y, w, h, h / 2f, Colors.withAlpha(0xFFFFFFFF, 0.10f + 0.22f * hover));
            SkinView.face(ctx, x + 4, y + 3, 12);
            PkFont.draw(ctx, textRenderer, name(), x + 22, y + (h - 9) / 2, 0xFFFFFFFF);
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder b) { appendDefaultNarrations(b); }
    }
}
