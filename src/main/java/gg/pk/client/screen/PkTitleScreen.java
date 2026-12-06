package gg.pk.client.screen;

import gg.pk.client.PkClient;
import gg.pk.client.bridge.BridgeMessages;
import gg.pk.client.config.PkConfig;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.theme.ThemeBackground;
import gg.pk.client.ui.BlockButton;
import gg.pk.client.ui.GlassButton;
import gg.pk.client.ui.PixelButton;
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

import gg.pk.client.ui.DynamicIcons;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.MultiplayerServerListPinger;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.ServerList;

import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The PK main menu. Minimal: the Minecraft world full screen, the PK logo in the middle, a few rounded see-through
 * buttons, your account top-left, coins and shortcuts top-right. Every vanilla function stays reachable
 * (Singleplayer, Multiplayer, Realms, Options, Language, Accessibility, Quit). Classic title screen is in Settings.
 */
public class PkTitleScreen extends Screen {
    private static volatile String lastWorldName;
    private static volatile String lastWorldDisplay;
    private static volatile boolean worldsRequested;

    private static final ExecutorService PING = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "PK Server Ping");
        t.setDaemon(true);
        return t;
    });
    private static final String[] TIPS = {
            "Press Right Shift in game to open the PK Menu.",
            "Pick your own accent colour in PK Menu, Settings.",
            "Colour filters only change the world. Your HUD stays sharp.",
            "Every menu works with Tab, arrows and Enter.",
            "Turn on Reduce motion in Settings for a calmer menu.",
            "Install Simple Voice Chat in one click from PK Menu, Voice.",
    };

    private final MultiplayerServerListPinger pinger = new MultiplayerServerListPinger();
    private final List<ServerInfo> servers = new ArrayList<>();
    private final float[][] dots = new float[46][5];   // x, y, speed, size, accent?
    private long openedAt;
    private int logoY, stackY, joinY, joinX, joinW, tileW, tiles;
    private int playerX, playerBottom, playerH;
    private boolean compactLogo, logoShown;

    public PkTitleScreen() {
        super(Text.literal("PK Client"));
    }

    @Override
    protected void init() {
        if (openedAt == 0) openedAt = System.currentTimeMillis();
        if (!worldsRequested) loadLastWorld();
        if (servers.isEmpty()) loadServers();
        if (dots[0][2] == 0) seedDots();

        int cx = this.width / 2;
        int bw = Math.min(224, this.width - 40);
        int bh = this.height < 260 ? 20 : 22;
        int gap = 5;
        boolean hasContinue = lastWorldName != null;
        boolean showLogo = true;
        int logoH = showLogo ? 66 : 0;
        int stackH = (hasContinue ? bh + gap : 0) + 3 * bh + 2 * gap;
        int tileH = 30;
        boolean showJoin = !servers.isEmpty() && client.isMultiplayerEnabled();
        int joinH = showJoin ? 22 + tileH : 0;
        int avail = this.height - 30 - 22;          // between the top chips and the bottom line
        if (showLogo && logoH + stackH + joinH > avail) { logoH = 40; }      // smaller logo first
        if (logoH + stackH + joinH > avail) { showJoin = false; joinH = 0; }  // then drop Quick Join
        if (logoH + stackH > avail) { showLogo = false; logoH = 0; }
        compactLogo = logoH == 40;
        logoShown = showLogo;
        int blockH = logoH + stackH + joinH;
        int top = Math.max(30, 30 + (avail - blockH) / 2);
        logoY = top;
        stackY = top + logoH;
        int x = cx - bw / 2, y = stackY;

        boolean first = System.currentTimeMillis() - openedAt < 300;   // animate only when the menu opens
        long step = 55;
        int n = 0;
        // PK Pixel main stack (feat/menu-v2): Continue (when there is a last world), Play, Multiplayer
        if (hasContinue) {
            String world = lastWorldName;
            PixelButton c = addDrawableChild(new PixelButton(x, y, bw, bh, "Continue",
                    true, () -> client.createIntegratedServerLoader().start(world, () -> client.setScreen(this))));
            c.setTooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.literal("Play " + lastWorldDisplay)));
            n++;
            y += bh + gap;
        }
        addDrawableChild(new PixelButton(x, y, bw, bh, "Play", !hasContinue, () -> client.setScreen(new SelectWorldScreen(this))));
        n++;
        y += bh + gap;
        PixelButton mp = addDrawableChild(new PixelButton(x, y, bw, bh, "Multiplayer", false, this::openMultiplayer));
        n++;
        if (!client.isMultiplayerEnabled()) {
            mp.active = false;
            mp.setTooltip(Tooltip.of(Text.literal("Multiplayer is turned off for this account.")));
        }
        y += bh + gap;
        // PK Menu, Party, Settings (+ a small Quit block)
        int qw = bh;
        int third = (bw - qw - 3 * gap) / 3;
        addDrawableChild(new PixelButton(x, y, third, bh, "PK Menu", false,
                () -> client.setScreen(new gg.pk.client.menu.PkMenuOverlay(this))));
        addDrawableChild(new PixelButton(x + third + gap, y, third, bh, "Party", false,
                () -> client.setScreen(new gg.pk.client.menu.PartyScreen(this))));
        addDrawableChild(new PixelButton(x + 2 * (third + gap), y, third, bh, "Settings", false,
                () -> client.setScreen(new OptionsScreen(this, client.options))));
        PixelButton q = addDrawableChild(new PixelButton(x + bw - qw, y, qw, bh, "X", false, client::scheduleStop));
        q.setTooltip(Tooltip.of(Text.literal("Quit game")));
        n++;
        y += bh;

        // Quick Join: up to three servers as tiles, one click to join
        tiles = 0;
        if (showJoin) {
            tiles = Math.min(3, servers.size());
            joinW = Math.min(this.width - 40, Math.max(bw, tiles * 132 + (tiles - 1) * gap));
            tileW = (joinW - (tiles - 1) * gap) / tiles;
            joinX = cx - joinW / 2;
            joinY = y + 12;
            for (int i = 0; i < tiles; i++) {
                ServerInfo info = servers.get(i);
                ServerTile t = new ServerTile(joinX + i * (tileW + gap), joinY + 12, tileW, tileH, info);
                if (first) t.appearAt = System.currentTimeMillis() + 120 + step * n + 40L * i;
                addDrawableChild(t);
            }
        }

        // your player, standing beside the menu on wide screens
        playerH = 0;
        int sideRoom = (this.width - bw) / 2;
        if (sideRoom >= 84 && this.height >= 200) {
            playerH = Math.max(64, Math.min(128, ((int) (this.height * 0.42) / 32) * 32));
            playerX = cx + bw / 2 + sideRoom / 2 + 2;
            playerBottom = Math.min(this.height - 30, stackY + stackH / 2 + playerH / 2 + 10);
        }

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
                () -> client.setScreen(new gg.pk.client.menu.PkMenuOverlay(this))).icon(Icons.MODS).iconOnly());
        if (gg.pk.client.compat.ReplayCompat.loaded()) {
            // ReplayMod adds "Replay Viewer" to the vanilla title screen, which the PK lobby replaces: offer it here.
            ix -= s + 4;
            addDrawableChild(new GlassButton(ix, 7, s, s, "Replay Viewer", () -> {
                if (!gg.pk.client.compat.ReplayCompat.openReplayViewer()) {
                    classicOnce = true;
                    client.setScreen(new net.minecraft.client.gui.screen.TitleScreen());
                }
            }).icon(Icons.REPLAY).iconOnly());
        }
        coinsRight = ix - 6;
    }

    private static boolean classicOnce;

    /** True once after the Replay Viewer fallback asked for the vanilla title screen (where ReplayMod's button is). */
    public static boolean consumeClassicOnce() {
        boolean v = classicOnce;
        classicOnce = false;
        return v;
    }

    private int coinsRight;

    private void seedDots() {
        Random r = new Random();
        for (float[] d : dots) {
            d[0] = r.nextFloat();
            d[1] = r.nextFloat();
            d[2] = 0.006f + r.nextFloat() * 0.014f;      // screen heights per second
            d[3] = 1 + r.nextInt(2);
            d[4] = r.nextFloat() < 0.18f ? 1 : 0;
        }
    }

    private void loadServers() {
        servers.clear();
        for (BridgeMessages.QuickJoin q : PkClient.launcherServers()) {
            servers.add(new ServerInfo(q.name(), q.address(), ServerInfo.ServerType.OTHER));
        }
        try {
            ServerList list = new ServerList(client);
            list.loadFile();
            for (int i = 0; i < list.size() && servers.size() < 3; i++) {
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

    @Override
    public void tick() { pinger.tick(); }

    @Override
    public void removed() { pinger.cancel(); }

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
            client.setScreen(new PkModsScreen(this));
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // ----- drawing -----

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ThemeBackground.Theme theme = ThemeBackground.current();
        if (theme == ThemeBackground.Theme.WORLD) {
            this.renderPanoramaBackground(ctx, delta);   // the slowly turning Minecraft world
            gg.pk.client.visual.PkBlur.behindMenu(ctx);
            ctx.fill(0, 0, this.width, this.height, Colors.withAlpha(0xFF0B0C0E, 0.38f));
        } else {
            ThemeBackground.render(ctx, theme, 0, 0, this.width, this.height, ThemeBackground.time());
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        TextRenderer tr = this.textRenderer;
        float in = PkConfig.get().reduceMotion ? 1f : Ease.outCubic(Math.min(1f, (System.currentTimeMillis() - openedAt) / 450f));

        // logo: mark + wordmark, centred
        if (logoShown) {
            int cx = this.width / 2;
            int alpha = (int) (255 * in);
            int lift = Math.round((1 - in) * 6);
            int sc = compactLogo ? 2 : 4;
            while (sc > 1 && PkFont.blockWidth(tr, "PK Client") * sc > this.width - 40) sc--;
            int wordW = PkFont.blockWidth(tr, "PK Client") * sc;
            int lx = cx - wordW / 2, ly = logoY + (compactLogo ? 4 : 6) + lift;
            int shadow = ThemeBackground.current() == ThemeBackground.Theme.PK_RED
                    ? Colors.mix(PkTheme.accent(), 0xFF000000, 0.45f) : Colors.withAlpha(0xFF000000, 0.45f);
            // pixel drop shadow, like the PK site's big letters
            PkFont.drawBlockScaled(ctx, tr, "PK Client", lx + sc, ly + sc, sc, Colors.withAlpha(shadow, in));
            PkFont.drawBlockScaled(ctx, tr, "PK Client", lx, ly, sc, (alpha << 24) | 0xFFFFFF);
            // "PK" in PK red over the white wordmark (PK Pixel logo)
            int pkRed = ThemeBackground.current() == ThemeBackground.Theme.PK_RED ? 0xFFFFFF : (PkTheme.accent() & 0xFFFFFF);
            PkFont.drawBlockScaled(ctx, tr, "PK", lx, ly, sc, (alpha << 24) | pkRed);
            String sub = "Minecraft " + PkClient.mcVersion() + "  \u00b7  Fabric";
            if (!compactLogo) PkFont.drawBlock(ctx, tr, sub, cx - PkFont.blockWidth(tr, sub) / 2, ly + 7 * sc + 8, Colors.withAlpha(0xFFFFFFFF, 0.8f * in));
        }

        // your player
        if (playerH > 0) {
            float pin = PkConfig.get().reduceMotion ? 1f : Ease.outCubic(Math.min(1f, Math.max(0f, (System.currentTimeMillis() - openedAt - 200) / 500f)));
            if (pin > 0.05f) {
                int shadowW = playerH / 3;
                Round.fill(ctx, playerX - shadowW / 2f, playerBottom - 2, shadowW, 4, 2, Colors.withAlpha(0xFF000000, 0.35f * pin));
                SkinView.draw(ctx, playerX, playerBottom + Math.round((1 - pin) * 10), playerH);
            }
        }

        // Quick Join heading
        if (tiles > 0) PkFont.draw(ctx, tr, "Quick Join", joinX + 2, joinY, Colors.withAlpha(0xFFFFFFFF, 0.6f * in));

        // coins pill (real balance only; "PK Coins" when the launcher has not sent one)
        coinPill(ctx, tr, coinsRight, 7, 18);

        // bottom corners
        String left = "PK Client " + PkClient.version();
        PkFont.draw(ctx, tr, left, 8, this.height - 14, Colors.withAlpha(0xFFFFFFFF, 0.45f));
        profileCorner(ctx, tr, 8, this.height - 22 - 30);
        // rotating tip, bottom centre, fades between tips
        long cycle = 7000;
        long el = System.currentTimeMillis() - openedAt;
        String tip = TIPS[(int) ((el / cycle) % TIPS.length)];
        float ph = (el % cycle) / (float) cycle;
        float ta = PkConfig.get().reduceMotion ? 1f : Math.min(1f, Math.min(ph, 1f - ph) * 10f);
        int tipW = PkFont.width(tr, tip);
        if (tipW + 2 * (PkFont.width(tr, "Copyright Mojang AB. Do not distribute!") + 16) < this.width && ta > 0.05f) {
            PkFont.draw(ctx, tr, tip, (this.width - tipW) / 2, this.height - 14, Colors.withAlpha(0xFFFFFFFF, 0.6f * ta));
        }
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

    /** PK name + role badge + level, from the launcher (PkLink); plain "Offline" chip when there is none. */
    private void profileCorner(DrawContext ctx, TextRenderer tr, int x, int y) {
        gg.pk.client.link.PkLink.PkProfile p = gg.pk.client.link.PkLink.profile();
        String name = p != null && !p.name().isEmpty() ? p.name() : client.getSession().getUsername();
        String role = p != null && !p.role().isEmpty() ? p.role().toUpperCase(java.util.Locale.ROOT) : null;
        String level = p != null && p.level() > 0 ? "LV " + p.level() : null;
        String status = gg.pk.client.link.PkLink.connected() ? (p == null ? "NOT SIGNED IN TO PK" : null) : "OFFLINE";
        int w = 30 + Math.max(PkFont.width(tr, name), 0) + 8;
        int badgeW = (role != null ? gg.pk.client.ui.Pixel.chipWidth(tr, role) + 4 : 0) + (level != null ? gg.pk.client.ui.Pixel.chipWidth(tr, level) : 0);
        if (status != null) badgeW = gg.pk.client.ui.Pixel.chipWidth(tr, status);
        w = Math.max(w, 30 + badgeW + 8);
        gg.pk.client.ui.Pixel.panel(ctx, x, y, w, 28, gg.pk.client.ui.Pixel.PANEL);
        gg.pk.client.ui.Pixel.rect(ctx, x + 4, y + 4, 20, 20, 0xFF0E0F12);
        SkinView.face(ctx, x + 6, y + 6, 16);
        PkFont.draw(ctx, tr, name, x + 30, y + 4, 0xFFFFFFFF);
        int bx = x + 30;
        if (status != null) {
            gg.pk.client.ui.Pixel.chip(ctx, tr, bx, y + 14, status, gg.pk.client.ui.Pixel.PANEL_HI, gg.pk.client.ui.Pixel.MUTED);
        } else {
            if (role != null) bx += gg.pk.client.ui.Pixel.chip(ctx, tr, bx, y + 14, role, roleColour(role), 0xFFFFFFFF) + 4;
            if (level != null) gg.pk.client.ui.Pixel.chip(ctx, tr, bx, y + 14, level, gg.pk.client.ui.Pixel.GOLD, 0xFF121316);
        }
    }

    private static int roleColour(String role) {
        return switch (role) {
            case "OWNER", "ADMIN", "STAFF" -> gg.pk.client.ui.Pixel.RED;
            case "VIP", "MVP", "PLUS" -> 0xFF8A6A12;
            case "CREATOR", "YOUTUBE" -> 0xFFB0306A;
            default -> 0xFF3A3C44;
        };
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

    /** One server: icon, name, players online. Click to join. */
    private final class ServerTile extends PressableWidget {
        private final ServerInfo info;
        private float hover;
        private long last = System.currentTimeMillis();
        long appearAt;

        ServerTile(int x, int y, int w, int h, ServerInfo info) {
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
            hover = Ease.approach(hover, (isHovered() || isFocused()) ? 1f : 0f, now - last, 140f);
            last = now;
            float fade = 1f;
            int slide = 0;
            if (appearAt != 0) {
                float t = Math.max(0f, Math.min(1f, (now - appearAt) / 380f));
                if (t >= 1f) appearAt = 0;
                fade = Ease.outCubic(t);
                slide = Math.round((1 - fade) * 8);
                if (fade < 0.06f) return;
            }
            int x = getX(), y = getY() + slide, w = getWidth(), h = getHeight();
            Round.fill(ctx, x, y, w, h, 5, Colors.withAlpha(0xFF0E0F12, (0.42f + 0.18f * hover) * fade));
            if (hover > 0.01f) Round.fill(ctx, x, y, w, h, 5, Colors.withAlpha(0xFFFFFFFF, 0.08f * hover * fade));
            Round.outline(ctx, x, y, w, h, 5, Colors.withAlpha(0xFFFFFFFF, (0.10f + 0.22f * hover) * fade));
            int is = h - 12;
            DynamicIcons.drawFavicon(ctx, info.address, info.getFavicon(), x + 6, y + 6, is);
            int tx = x + 6 + is + 7, tw = x + w - 6 - tx;
            PkFont.draw(ctx, textRenderer, PkDraw.ellipsize(textRenderer, info.name, tw), tx, y + 5, Colors.withAlpha(0xFFFFFFFF, fade));
            String status;
            int sc = Colors.withAlpha(0xFFB4B8C0, fade);
            switch (info.getStatus()) {
                case SUCCESSFUL -> status = info.players != null
                        ? String.format(java.util.Locale.ROOT, "%,d online", info.players.online()) : info.ping + " ms";
                case INCOMPATIBLE -> status = "Other version";
                case UNREACHABLE -> status = "Offline";
                default -> status = "Checking\u2026";
            }
            if (hover > 0.5f && info.getStatus() != ServerInfo.Status.UNREACHABLE) { status = "Join"; sc = Colors.withAlpha(PkTheme.accent(), fade); }
            PkFont.draw(ctx, textRenderer, PkDraw.ellipsize(textRenderer, status, tw), tx, y + 16, sc);
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder b) { appendDefaultNarrations(b); }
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
