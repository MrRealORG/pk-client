package gg.pk.client.screen;

import gg.pk.client.PkClient;
import gg.pk.client.bridge.BridgeMessages;
import gg.pk.client.config.PkConfig;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.BlockButton;
import gg.pk.client.ui.DynamicIcons;
import gg.pk.client.ui.Icons;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.PkFont;
import gg.pk.client.ui.Round;
import gg.pk.client.ui.SkinView;
import gg.pk.client.util.Colors;
import gg.pk.client.util.Ease;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerWarningScreen;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.screen.option.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.PressableWidget;
import net.minecraft.client.network.MultiplayerServerListPinger;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.ServerList;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.text.Text;

import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The PK home screen, laid out like PK Launcher's home: a red "Ready to Play" hero with your player and the
 * Launch button, Quick Join on the right, News and Your game underneath, coins and shortcuts in the top bar.
 * Every vanilla function stays reachable; the Classic title screen switch is in PK Menu, Settings.
 */
public class PkTitleScreen extends Screen {
    private static final ExecutorService PING = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "PK Server Ping");
        t.setDaemon(true);
        return t;
    });
    private static final Set<String> NOT_MODS = Set.of("java", "minecraft", "fabricloader", "mixinextras", "pk-client");

    private static volatile String lastWorldName;
    private static volatile String lastWorldDisplay;
    private static volatile int worldCount = -1;
    private static volatile boolean worldsRequested;

    private final MultiplayerServerListPinger pinger = new MultiplayerServerListPinger();
    private final List<ServerInfo> servers = new ArrayList<>();
    private final float[][] dots = new float[40][5];
    private final int[] hills = new int[96];
    private long openedAt;

    // layout (GUI units)
    private int m, topH, heroX, heroY, heroW, heroH, rowY, rowH, newsW, sideX, sideW, sideY, sideH;
    private boolean side, bottomRow;
    private int serverRows, shortcutsY;

    public PkTitleScreen() {
        super(Text.literal("PK Client"));
    }

    @Override
    protected void init() {
        if (openedAt == 0) openedAt = System.currentTimeMillis();
        if (!worldsRequested) loadLastWorld();
        if (servers.isEmpty()) loadServers();
        if (dots[0][2] == 0) seed();

        m = this.width < 420 ? 6 : 8;
        topH = 26;
        side = this.width >= 380;
        sideW = side ? Math.max(118, Math.min(168, (int) (this.width * 0.3))) : 0;
        sideX = this.width - m - sideW;
        heroX = m;
        heroY = topH + 2;
        heroW = (side ? sideX - 6 : this.width - m) - heroX;
        int bottom = this.height - 14;
        int avail = bottom - heroY;
        bottomRow = avail >= 170;
        heroH = bottomRow ? Math.max(118, Math.min(170, (int) (avail * 0.62))) : avail;
        rowY = heroY + heroH + 6;
        rowH = bottom - rowY;
        newsW = (heroW - 6) * 3 / 5;
        sideY = heroY;
        sideH = bottom - sideY;

        // ---- top bar: shortcuts (right)
        int s = 18, ix = this.width - m - s;
        addTop(ix, "Quit game", Icons.QUIT, client::scheduleStop);
        ix -= s + 3;
        addTop(ix, "PK Menu", Icons.SETTINGS, () -> client.setScreen(new PkMenuScreen(this)));
        ix -= s + 3;
        addTop(ix, "Skins", Icons.SKINS, () -> client.setScreen(new PkMenuScreen(this, PkMenuScreen.Page.SKINS)));
        ix -= s + 3;
        addTop(ix, "Accessibility", Icons.VISUALS, () -> client.setScreen(new AccessibilityOptionsScreen(this, client.options)));
        ix -= s + 3;
        addTop(ix, "Language", Icons.FRIENDS, () -> client.setScreen(new LanguageOptionsScreen(this, client.options, client.getLanguageManager())));
        coinsRight = ix - 6;

        // ---- hero buttons
        int bx = heroX + 12, by = heroY + heroH - 12 - 26;
        boolean hasContinue = lastWorldName != null;
        String world = lastWorldName;
        String playLabel = hasContinue ? "Continue" : "Play";
        int playW = Math.min(132, heroW / 2);
        addDrawableChild(new BlockButton(bx, by, playW, 26, playLabel, BlockButton.Kind.LAUNCH,
                hasContinue ? () -> client.createIntegratedServerLoader().start(world, () -> client.setScreen(this))
                        : () -> client.setScreen(new SelectWorldScreen(this))));
        int tx = bx + playW + 4;
        BlockButton worlds = addDrawableChild(new BlockButton(tx, by, 26, 26, "Singleplayer worlds", BlockButton.Kind.TILE,
                () -> client.setScreen(new SelectWorldScreen(this))).icon(Icons.PACKS));
        tx += 30;
        BlockButton mp = addDrawableChild(new BlockButton(tx, by, 26, 26, "Multiplayer", BlockButton.Kind.TILE, this::openMultiplayer).icon(Icons.SERVER));
        tx += 30;
        BlockButton realms = new BlockButton(tx, by, 26, 26, "Realms", BlockButton.Kind.TILE,
                () -> client.setScreen(new RealmsMainScreen(this))).icon(Icons.FRIENDS);
        if (tx + 26 < heroX + heroW * 0.62) { addDrawableChild(realms); tx += 30; }
        if (tx + 26 < heroX + heroW * 0.62) {
            addDrawableChild(new BlockButton(tx, by, 26, 26, "Options", BlockButton.Kind.TILE,
                    () -> client.setScreen(new OptionsScreen(this, client.options))).icon(Icons.SETTINGS));
        }
        if (!client.isMultiplayerEnabled()) {
            mp.active = false;
            realms.active = false;
            mp.setTooltip(Tooltip.of(Text.literal("Multiplayer is turned off for this account.")));
        }
        worlds.active = true;

        // ---- side: quick join rows + shortcuts
        serverRows = 0;
        if (side) {
            int ry = sideY + 34;
            int rowHh = 24;
            int maxRows = Math.max(0, (sideH - 34 - 64) / (rowHh + 3));
            serverRows = Math.min(maxRows, Math.min(4, servers.size()));
            for (int i = 0; i < serverRows; i++) {
                addDrawableChild(new ServerRow(sideX + 6, ry, sideW - 12, rowHh, servers.get(i)));
                ry += rowHh + 3;
            }
            if (servers.isEmpty()) ry += 26;
            shortcutsY = Math.max(ry + 6, sideY + sideH - 58);
            int tw = (sideW - 12 - 8) / 3;
            int ty = shortcutsY + 16;
            addDrawableChild(new BlockButton(sideX + 6, ty, tw, 34, "Mods", BlockButton.Kind.TILE,
                    () -> client.setScreen(new PkMenuScreen(this, PkMenuScreen.Page.MODS))).icon(Icons.MODS));
            addDrawableChild(new BlockButton(sideX + 10 + tw, ty, tw, 34, "Resource Packs", BlockButton.Kind.TILE,
                    () -> client.setScreen(new PkMenuScreen(this, PkMenuScreen.Page.PACKS))).icon(Icons.PACKS));
            addDrawableChild(new BlockButton(sideX + 14 + 2 * tw, ty, tw, 34, "Shaders", BlockButton.Kind.TILE,
                    () -> client.setScreen(new PkMenuScreen(this, PkMenuScreen.Page.SHADERS))).icon(Icons.SHADERS));
        }
    }

    private int coinsRight;

    private void addTop(int x, String name, int icon, Runnable r) {
        addDrawableChild(new BlockButton(x, 4, 18, 18, name, BlockButton.Kind.TILE, r).icon(icon));
    }

    private void seed() {
        Random r = new Random(7);
        for (float[] d : dots) {
            d[0] = r.nextFloat();
            d[1] = r.nextFloat();
            d[2] = 0.006f + r.nextFloat() * 0.012f;
            d[3] = 1 + r.nextInt(2);
            d[4] = r.nextFloat() < 0.35f ? 1 : 0;
        }
        // stepped pixel hills, like the launcher's horizon
        double a = r.nextDouble() * 10, b = r.nextDouble() * 10;
        for (int i = 0; i < hills.length; i++) {
            hills[i] = (int) Math.round(3 + 2.2 * Math.sin(i * 0.23 + a) + 1.6 * Math.sin(i * 0.61 + b));
        }
    }

    private void openMultiplayer() {
        client.setScreen(client.options.skipMultiplayerWarning ? new MultiplayerScreen(this) : new MultiplayerWarningScreen(this));
    }

    /** Most recently played world (off the main thread), plus the world count for Your game. */
    private void loadLastWorld() {
        worldsRequested = true;
        try {
            var list = client.getLevelStorage().getLevelList();
            worldCount = list.levels().size();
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
    public static void refreshWorlds() { worldsRequested = false; lastWorldName = null; worldCount = -1; }

    private void loadServers() {
        servers.clear();
        for (BridgeMessages.QuickJoin q : PkClient.launcherServers()) {
            servers.add(new ServerInfo(q.name(), q.address(), ServerInfo.ServerType.OTHER));
        }
        try {
            ServerList list = new ServerList(client);
            list.loadFile();
            for (int i = 0; i < list.size() && servers.size() < 4; i++) {
                ServerInfo s = list.get(i);
                if (servers.stream().noneMatch(e -> e.address.equalsIgnoreCase(s.address))) servers.add(s);
            }
        } catch (Exception e) {
            PkClient.LOG.debug("Could not read saved servers", e);
        }
        if (!client.isMultiplayerEnabled()) return;
        for (ServerInfo s : servers) {
            if (s.getStatus() != ServerInfo.Status.INITIAL) continue;
            s.setStatus(ServerInfo.Status.PINGING);
            s.label = Text.empty();
            s.playerCountLabel = Text.empty();
            PING.submit(() -> {
                try {
                    pinger.add(s, () -> {}, () -> s.setStatus(ServerInfo.Status.SUCCESSFUL));
                } catch (UnknownHostException e) {
                    s.setStatus(ServerInfo.Status.UNREACHABLE);
                } catch (Exception e) {
                    s.setStatus(ServerInfo.Status.UNREACHABLE);
                }
            });
        }
    }

    private static int modCount() {
        return (int) FabricLoader.getInstance().getAllMods().stream()
                .filter(c -> c.getContainingMod().isEmpty())
                .map(c -> c.getMetadata().getId())
                .filter(id -> !NOT_MODS.contains(id) && !id.startsWith("fabric"))
                .count();
    }

    @Override
    public void tick() { pinger.tick(); }

    @Override
    public void removed() { pinger.cancel(); }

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

    // ------------------------------------------------------------------ drawing

    /** Background is painted in render() before the cards; Screen.render's own background call does nothing. */
    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {}

    private void paintBackground(DrawContext ctx, float delta) {
        int bg = PkTheme.background();
        if (PkConfig.get().worldBackground) {
            this.renderPanoramaBackground(ctx, delta);   // the slowly turning Minecraft world
            this.applyBlur();
            ctx.fill(0, 0, this.width, this.height, Colors.withAlpha(bg, 0.80f));
        } else {
            ctx.fill(0, 0, this.width, this.height, bg);
        }
        // stepped pixel horizon in two layers of the accent, solid colours only
        int step = Math.max(6, this.width / hills.length + 1);
        int base = this.height - (int) (this.height * 0.18);
        for (int i = 0; i * step < this.width; i++) {
            int h1 = hills[i % hills.length] * 6;
            int h2 = hills[(i * 3 + 17) % hills.length] * 4;
            ctx.fill(i * step, base - h1, (i + 1) * step, this.height, Colors.withAlpha(PkTheme.accent(), 0.07f));
            ctx.fill(i * step, base + 18 - h2, (i + 1) * step, this.height, Colors.withAlpha(PkTheme.accent(), 0.06f));
        }
        drawDots(ctx);
    }

    private void drawDots(DrawContext ctx) {
        boolean still = PkConfig.get().reduceMotion;
        double t = still ? 0 : (System.currentTimeMillis() - openedAt) / 1000.0;
        for (float[] d : dots) {
            double yy = (d[1] - t * d[2]) % 1.0;
            if (yy < 0) yy += 1.0;
            int x = (int) (d[0] * this.width), y = (int) (yy * this.height);
            int size = (int) d[3] + 1;
            float edge = (float) Math.min(1.0, Math.min(yy, 1.0 - yy) * 6);
            int c = d[4] == 1 ? Colors.withAlpha(0xFFFF8F96, 0.55f * edge) : Colors.withAlpha(0xFFF3F1EE, 0.30f * edge);
            if ((c >>> 24) > 3) ctx.fill(x, y, x + size, y + size, c);
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        TextRenderer tr = this.textRenderer;
        float in = PkConfig.get().reduceMotion ? 1f : Ease.outCubic(Math.min(1f, (System.currentTimeMillis() - openedAt) / 420f));
        paintBackground(ctx, delta);

        // ---- top bar
        PkDraw.mark(ctx, m, 5, 16);
        PkFont.drawBlockScaled(ctx, tr, "PK Client", m + 21, 6, 2, 0xFFF3F1EE);
        coinChip(ctx, tr, coinsRight, 4);

        // ---- hero
        int lift = Math.round((1 - in) * 8);
        int hy = heroY + lift;
        Round.fill(ctx, heroX, hy, heroW, heroH, 6, PkTheme.accent());
        ctx.fill(heroX + 6, hy + heroH - 3, heroX + heroW - 6, hy + heroH, Colors.withAlpha(0xFF000000, 0.18f));
        // your player, big and cut off by the hero like the launcher's Steve
        int skinH = Math.max(64, ((int) (heroH * 1.5) / 32) * 32);
        int skinHalfW = skinH / 4;                       // a skin is 16 px wide in a 32 px height
        int skinX = heroX + heroW - skinHalfW - 14;
        boolean showSkin = heroW >= 240;
        int textRight = showSkin ? skinX - skinHalfW - 6 : heroX + heroW - 12;
        if (showSkin) {
            ctx.enableScissor(heroX, hy, heroX + heroW, hy + heroH);
            SkinView.draw(ctx, skinX, hy + heroH + skinH * 2 / 5, skinH);
            ctx.disableScissor();
        }
        // playing as
        String name = SkinView.launcherName() != null ? SkinView.launcherName() : client.getSession().getUsername();
        int chipW = Math.max(PkFont.blockWidth(tr, "Playing as"), PkFont.boldWidth(tr, name)) + 34;
        Round.fill(ctx, heroX + 10, hy + 10, chipW, 26, 4, Colors.withAlpha(0xFF000000, 0.22f));
        Round.fill(ctx, heroX + 13, hy + 13, 20, 20, 3, 0xFFF3F1EE);
        SkinView.face(ctx, heroX + 15, hy + 15, 16);
        PkFont.drawBlock(ctx, tr, "Playing as", heroX + 38, hy + 14, 0xFFFFD2D4);
        PkFont.drawBold(ctx, tr, name, heroX + 38, hy + 23, 0xFFFFFFFF);
        // version pill
        String ver = "Fabric " + PkClient.mcVersion();
        int vw = PkFont.blockWidth(tr, ver) + 14;
        if (heroW - chipW - 30 > vw) {
            Round.fill(ctx, heroX + heroW - 10 - vw, hy + 10, vw, 16, 4, Colors.withAlpha(0xFF000000, 0.28f));
            PkFont.drawBlock(ctx, tr, ver, heroX + heroW - 3 - vw, hy + 14, 0xFFFFFFFF);
        }
        // mods chip + title + subtitle
        int textW = textRight - (heroX + 12);
        int ty = hy + heroH - 12 - 26 - 8;
        String sub = lastWorldName != null ? "Jump back into " + lastWorldDisplay + ", or pick another world." : "Pick a world or join a server to start playing.";
        ty -= 10;
        PkFont.draw(ctx, tr, PkDraw.ellipsize(tr, sub, textW), heroX + 12, ty, 0xFFFFFFFF);
        float titleScale = heroH >= 140 ? 2.4f : 2f;
        while (titleScale > 1.2f && PkFont.boldScaledWidth(tr, "Ready to Play", titleScale) > textW) titleScale -= 0.2f;
        ty -= (int) (11 * titleScale) + 3;
        PkFont.drawBoldScaled(ctx, tr, "Ready to Play", heroX + 12, ty, titleScale, 0xFFFFFFFF);
        String mods = modCount() + " mods";
        int mw = PkFont.blockWidth(tr, mods) + 24;
        if (ty - 20 > hy + 40) {
            Round.fill(ctx, heroX + 12, ty - 20, mw, 15, 7.5f, Colors.withAlpha(0xFF000000, 0.22f));
            PkDraw.icon(ctx, Icons.MODS, heroX + 17, ty - 17, 9, 0xFFFFFFFF);
            PkFont.drawBlock(ctx, tr, mods, heroX + 30, ty - 16, 0xFFFFFFFF);
        }

        // ---- bottom row: news + your game
        if (bottomRow && rowH >= 50) {
            int ny = rowY + lift / 2;
            card(ctx, heroX, ny, newsW, rowH);
            sectionLabel(ctx, tr, "News", "From PK Launcher", heroX + 8, ny + 7);
            List<BridgeMessages.NewsItem> news = PkClient.news();
            int ly = ny + 32;
            if (news.isEmpty()) {
                PkFont.draw(ctx, tr, PkDraw.ellipsize(tr, PkClient.launcherConnected() ? "No news right now." : "Start the game from PK Launcher to see PK news.", newsW - 16),
                        heroX + 8, ly, PkTheme.muted());
            } else {
                for (int i = 0; i < news.size() && ly + 10 < ny + rowH - 4; i++) {
                    BridgeMessages.NewsItem n = news.get(i);
                    ctx.fill(heroX + 8, ly + 1, heroX + 10, ly + 8, PkTheme.accent());
                    int dw = n.date() == null ? 0 : PkFont.width(tr, n.date());
                    PkFont.draw(ctx, tr, PkDraw.ellipsize(tr, n.title(), newsW - 26 - dw), heroX + 15, ly, 0xFFF3F1EE);
                    if (dw > 0) PkFont.draw(ctx, tr, n.date(), heroX + newsW - 8 - dw, ly, PkTheme.muted());
                    ly += 13;
                }
            }
            int gx = heroX + newsW + 6, gw = heroW - newsW - 6;
            card(ctx, gx, ny, gw, rowH);
            sectionLabel(ctx, tr, "Your game", null, gx + 8, ny + 7);
            int sy = ny + 24;
            stat(ctx, tr, gx + 8, sy, gw - 16, "Worlds", worldCount < 0 ? "\u2026" : Integer.toString(worldCount));
            stat(ctx, tr, gx + 8, sy + 13, gw - 16, "Mods", Integer.toString(modCount()));
            if (sy + 26 + 9 < ny + rowH) stat(ctx, tr, gx + 8, sy + 26, gw - 16, "Servers", Integer.toString(servers.size()));
            if (sy + 39 + 9 < ny + rowH) stat(ctx, tr, gx + 8, sy + 39, gw - 16, "PK Client", PkClient.version());
        }

        // ---- side: quick join + get more
        if (side) {
            int sy = sideY + lift / 2;
            card(ctx, sideX, sy, sideW, sideH);
            sectionLabel(ctx, tr, "Quick Join", "Your servers", sideX + 8, sy + 7);
            if (servers.isEmpty()) {
                PkFont.draw(ctx, tr, PkDraw.ellipsize(tr, "Add a server in Multiplayer.", sideW - 16), sideX + 8, sy + 36, PkTheme.muted());
            }
            sectionLabel(ctx, tr, "Get more", null, sideX + 8, shortcutsY + 2);
        }

        super.render(ctx, mouseX, mouseY, delta);

        // ---- footer
        PkFont.draw(ctx, tr, "PK Client " + PkClient.version(), m, this.height - 11, Colors.withAlpha(0xFFF3F1EE, 0.45f));
        String right = "Copyright Mojang AB. Do not distribute!";
        PkFont.draw(ctx, tr, right, this.width - m - PkFont.width(tr, right), this.height - 11, Colors.withAlpha(0xFFF3F1EE, 0.45f));
    }

    private static void card(DrawContext ctx, int x, int y, int w, int h) {
        Round.fill(ctx, x, y, w, h, 6, Colors.withAlpha(PkTheme.panel(), 0.94f));
        Round.outline(ctx, x, y, w, h, 6, PkTheme.border());
    }

    /** "/ NEWS" style label like the launcher: red slash, block letters, optional muted line under it. */
    private static void sectionLabel(DrawContext ctx, TextRenderer tr, String title, String sub, int x, int y) {
        for (int i = 0; i < 7; i++) ctx.fill(x + 3 - i / 3, y + i, x + 5 - i / 3, y + i + 1, PkTheme.accent());
        PkFont.drawBlock(ctx, tr, title, x + 8, y, 0xFFF3F1EE);
        if (sub != null) PkFont.draw(ctx, tr, sub, x + 8, y + 10, PkTheme.muted());
    }

    private static void stat(DrawContext ctx, TextRenderer tr, int x, int y, int w, String label, String value) {
        PkFont.draw(ctx, tr, label, x, y, PkTheme.muted());
        int vw = PkFont.boldWidth(tr, value);
        PkFont.drawBold(ctx, tr, value, x + w - vw, y, 0xFFF3F1EE);
    }

    /** Gold coin + balance, like the launcher. Shows "PK Coins" (no number) until the launcher sends one. */
    private static void coinChip(DrawContext ctx, TextRenderer tr, int right, int y) {
        boolean known = PkClient.coins() != null;
        String t = known ? PkClient.coinsText() : "PK Coins";
        int w = 6 + 12 + 5 + PkFont.boldWidth(tr, t) + 8;
        int x = right - w;
        Round.fill(ctx, x, y, w, 18, 9, 0xFF1C1E22);
        Round.outline(ctx, x, y, w, 18, 9, 0xFF2E3137);
        Round.fill(ctx, x + 5, y + 3, 12, 12, 6, known ? 0xFFF5B700 : 0xFF5A5E66);
        PkFont.drawBlock(ctx, tr, "P", x + 9, y + 5, known ? 0xFF6B4A00 : 0xFF1C1E22);
        PkFont.drawBold(ctx, tr, t, x + 22, y + 5, known ? 0xFFF5B700 : PkTheme.muted());
    }

    /** One Quick Join server: icon, name, players online; click to join. */
    private final class ServerRow extends PressableWidget {
        private final ServerInfo info;
        private float hover;
        private long last = System.currentTimeMillis();

        ServerRow(int x, int y, int w, int h, ServerInfo info) {
            super(x, y, w, h, Text.literal("Join " + info.name));
            this.info = info;
        }

        @Override
        public void onPress() { ConnectScreen.connect(PkTitleScreen.this, client, ServerAddress.parse(info.address), info, false, null); }

        @Override
        public void playDownSound(SoundManager sm) { PkButton.playClick(sm); }

        @Override
        protected void renderWidget(DrawContext ctx, int mx, int my, float d) {
            long now = System.currentTimeMillis();
            hover = Ease.approach(hover, (isHovered() || isFocused()) ? 1f : 0f, now - last, 120f);
            last = now;
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            if (hover > 0.01f) Round.fill(ctx, x, y, w, h, 4, Colors.withAlpha(PkTheme.panelRaised(), hover));
            ctx.fill(x + 2, y + h, x + w - 2, y + h + 1, Colors.withAlpha(PkTheme.border(), 0.6f));
            DynamicIcons.drawFavicon(ctx, info.address, info.getFavicon(), x + 3, y + 3, h - 6);
            int tx = x + h + 2, tw = w - (tx - x) - 16;
            PkFont.drawBold(ctx, textRenderer, PkDraw.ellipsize(textRenderer, info.name, tw), tx, y + 3, 0xFFF3F1EE);
            String status;
            switch (info.getStatus()) {
                case SUCCESSFUL -> status = info.players != null
                        ? String.format(Locale.ROOT, "%,d online", info.players.online()) : info.ping + " ms";
                case INCOMPATIBLE -> status = "Other version";
                case UNREACHABLE -> status = "Offline";
                default -> status = info.address;
            }
            PkFont.draw(ctx, textRenderer, PkDraw.ellipsize(textRenderer, status, tw), tx, y + 13, PkTheme.muted());
            int ac = Colors.mix(PkTheme.muted(), PkTheme.accent(), hover);
            PkDraw.icon(ctx, Icons.PLAY, x + w - 12, y + (h - 8) / 2, 8, ac);
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder b) { appendDefaultNarrations(b); }
    }
}
