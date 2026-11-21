package gg.pk.client.screen;

import gg.pk.client.PkClient;
import gg.pk.client.bridge.BridgeMessages;
import gg.pk.client.config.PkConfig;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.DynamicIcons;
import gg.pk.client.ui.Icons;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.PkToggle;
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
import net.minecraft.client.gui.screen.option.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.network.MultiplayerServerListPinger;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.ServerList;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.net.UnknownHostException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The PK lobby: replaces the vanilla title screen. Every vanilla function stays reachable
 * (Singleplayer, Multiplayer, Realms, Options, Language, Accessibility, Quit), and a Classic switch lives in Settings.
 */
public class PkTitleScreen extends Screen {
    private static final ExecutorService PING = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "PK Server Ping");
        t.setDaemon(true);
        return t;
    });
    private static final long SESSION_START = System.currentTimeMillis();
    private static final String[] TIPS = {
            "Press Right Shift in game to open the PK Menu.",
            "Pick your own accent colour in PK Menu, Settings.",
            "Colour filters only change the world. Your HUD stays sharp.",
            "Turn on Reduce motion in Settings for a calmer UI.",
            "Edit lobby lets you add, remove and reorder these cards.",
            "Every menu works with Tab, arrows and Enter. No mouse needed.",
    };

    private static volatile String lastWorldName;
    private static volatile String lastWorldDisplay;
    private static volatile boolean worldsRequested;

    private final MultiplayerServerListPinger pinger = new MultiplayerServerListPinger();
    private final List<ServerInfo> servers = new ArrayList<>();
    private boolean editing;
    private long openedAt;

    // layout
    private int topH, bottomH, leftX, leftW, rightX, rightW, midY, midH, heroH;
    private final List<Card> cards = new ArrayList<>();

    private record Card(String id, int x, int y, int w, int h) {}

    public PkTitleScreen() {
        super(Text.literal("PK Client"));
    }

    @Override
    protected void init() {
        if (openedAt == 0) openedAt = System.currentTimeMillis();
        if (servers.isEmpty()) loadServers();
        TextRenderer tr = this.textRenderer;
        boolean compact = this.width < 400 || this.height < 240;
        int m = compact ? 6 : 10;
        topH = 20;
        bottomH = 22;
        midY = topH + 4;
        midH = this.height - topH - bottomH - 8;
        leftX = m;
        leftW = Math.max(104, Math.min(170, (int) (this.width * 0.3)));
        rightX = leftX + leftW + (compact ? 6 : 10);
        rightW = this.width - rightX - m;

        // left column: one obvious first tap
        if (!worldsRequested) loadLastWorld();
        int y = midY;
        int playH = midH >= 150 ? 36 : 28;
        if (lastWorldName != null) {
            String world = lastWorldName;
            addDrawableChild(new PkButton(leftX, y, leftW, playH, "Continue", PkButton.Style.PRIMARY,
                    () -> client.createIntegratedServerLoader().start(world, () -> client.setScreen(this)))
                    .icon(Icons.PLAY).subtitle(playH >= 30 ? lastWorldDisplay : null));
            y += playH + 4;
        }
        int rowH = midH >= 150 ? 20 : 17;
        if (lastWorldName != null) {
            addDrawableChild(new PkButton(leftX, y, leftW, rowH, "All worlds", PkButton.Style.SECONDARY,
                    () -> client.setScreen(new SelectWorldScreen(this))).icon(Icons.PACKS));
            y += rowH + 3;
        } else {
            addDrawableChild(new PkButton(leftX, y, leftW, playH, "Play", PkButton.Style.PRIMARY,
                    () -> client.setScreen(new SelectWorldScreen(this))).icon(Icons.PLAY).subtitle(playH >= 30 ? "Singleplayer" : null));
            y += playH + 4;
        }
        PkButton mp = addDrawableChild(new PkButton(leftX, y, leftW, rowH, "Multiplayer", PkButton.Style.SECONDARY, this::openMultiplayer).icon(Icons.SERVER));
        y += rowH + 3;
        PkButton realms = addDrawableChild(new PkButton(leftX, y, leftW, rowH, "Realms", PkButton.Style.SECONDARY,
                () -> client.setScreen(new RealmsMainScreen(this))).icon(Icons.FRIENDS));
        if (!client.isMultiplayerEnabled()) {
            Tooltip off = Tooltip.of(Text.literal("Multiplayer is turned off for this account."));
            mp.active = false;
            mp.setTooltip(off);
            realms.active = false;
            realms.setTooltip(off);
        }
        y += rowH + 3;
        addDrawableChild(new PkButton(leftX, y, leftW, rowH, "PK Menu", PkButton.Style.SECONDARY,
                () -> client.setScreen(new PkMenuScreen(this))).icon(Icons.SETTINGS));
        y += rowH + 3;
        if (y + rowH <= midY + midH) {
            addDrawableChild(new PkButton(leftX, y, leftW, rowH, editing ? "Done editing" : "Edit lobby", PkButton.Style.GHOST,
                    () -> { editing = !editing; clearAndInit(); }).icon(Icons.HUD));
        }

        // bottom bar
        int bx = m, by = this.height - bottomH + 3, bh = 16;
        bx = bar(bx, by, bh, "Options", () -> client.setScreen(new OptionsScreen(this, client.options)));
        bx = bar(bx, by, bh, "Mods", () -> client.setScreen(new PkMenuScreen(this, PkMenuScreen.Page.MODS)));
        bx = bar(bx, by, bh, "Skins", () -> client.setScreen(new PkMenuScreen(this, PkMenuScreen.Page.SKINS)));
        bx = bar(bx, by, bh, "Accounts", () -> client.setScreen(new PkMenuScreen(this, PkMenuScreen.Page.ACCOUNTS)));
        bx = iconBar(bx, by, bh, Identifier.ofVanilla("icon/language"), "Language",
                () -> client.setScreen(new LanguageOptionsScreen(this, client.options, client.getLanguageManager())));
        iconBar(bx, by, bh, Identifier.ofVanilla("icon/accessibility"), "Accessibility",
                () -> client.setScreen(new AccessibilityOptionsScreen(this, client.options)));
        int quitW = tr.getWidth("Quit") + 14;
        addDrawableChild(new PkButton(this.width - m - quitW, by, quitW, bh, "Quit", PkButton.Style.DANGER, client::scheduleStop));

        heroH = Math.max(52, Math.min(110, (int) (midH * 0.42)));
        if (editing) buildEditor();
        else layoutCards();
    }

    private int bar(int x, int y, int h, String label, Runnable r) {
        int w = this.textRenderer.getWidth(label) + 14;
        addDrawableChild(new PkButton(x, y, w, h, label, PkButton.Style.GHOST, r));
        return x + w + 2;
    }

    private int iconBar(int x, int y, int h, Identifier sprite, String name, Runnable r) {
        PkButton b = new PkButton(x, y, h, h, "", PkButton.Style.GHOST, r) {
            @Override
            protected void renderWidget(DrawContext ctx, int mx, int my, float d) {
                super.renderWidget(ctx, mx, my, d);
                ctx.drawGuiTexture(RenderLayer::getGuiTextured, sprite, getX() + (getWidth() - 15) / 2, getY() + (getHeight() - 15) / 2, 15, 15);
            }
        };
        b.setTooltip(Tooltip.of(Text.literal(name)));
        b.setMessage(Text.literal(name));
        addDrawableChild(b);
        return x + h + 2;
    }

    private void openMultiplayer() {
        client.setScreen(client.options.skipMultiplayerWarning ? new MultiplayerScreen(this) : new MultiplayerWarningScreen(this));
    }

    // ----- lobby widgets -----

    private void layoutCards() {
        cards.clear();
        List<String> ids = PkConfig.get().lobbyWidgets;
        int top = midY + heroH + 6;
        int avail = midY + midH - top;
        if (ids.isEmpty() || avail < 30) return;
        int cols = rightW >= 300 ? 2 : 1;
        int colW = (rightW - (cols - 1) * 6) / cols;
        // quick join gets a whole column when there are two
        List<List<String>> columns = new ArrayList<>();
        for (int i = 0; i < cols; i++) columns.add(new ArrayList<>());
        if (cols == 1) {
            columns.get(0).addAll(ids);
        } else if (ids.contains("quickjoin")) {
            columns.get(0).add("quickjoin");
            for (String id : ids) if (!id.equals("quickjoin")) columns.get(1).add(id);
            if (columns.get(1).isEmpty()) { cols = 1; colW = rightW; }
        } else {
            for (int i = 0; i < ids.size(); i++) columns.get(i % 2).add(ids.get(i));
            if (columns.get(1).isEmpty()) { cols = 1; colW = rightW; }
        }
        for (int ci = 0; ci < cols; ci++) {
            List<String> col = columns.get(ci);
            if (col.isEmpty()) continue;
            int fit = col.size();
            while (fit > 0 && (avail - (fit - 1) * 6) / fit < 34) fit--;
            if (fit == 0) continue;
            int h = (avail - (fit - 1) * 6) / fit;
            int x = rightX + ci * (colW + 6);
            for (int i = 0; i < fit; i++) {
                Card card = new Card(col.get(i), x, top + i * (h + 6), colW, h);
                cards.add(card);
                if (card.id.equals("quickjoin")) addJoinButtons(card);
            }
        }
    }

    private void addJoinButtons(Card card) {
        int rows = Math.max(0, (card.h - 18) / 18);
        for (int i = 0; i < Math.min(rows, servers.size()); i++) {
            ServerInfo info = servers.get(i);
            int by = card.y + 16 + i * 18 + 2;
            PkButton join = new PkButton(card.x + card.w - 34, by, 30, 14, "Join", PkButton.Style.PRIMARY, () -> join(info));
            join.active = client.isMultiplayerEnabled();
            addDrawableChild(join);
        }
    }

    private void join(ServerInfo info) {
        ConnectScreen.connect(this, client, ServerAddress.parse(info.address), info, false, null);
    }

    private void buildEditor() {
        int y = midY + heroH + 6 + 14;
        int x = rightX;
        int w = rightW;
        List<String> order = new ArrayList<>(PkConfig.get().lobbyWidgets);
        for (String id : List.of("quickjoin", "news", "clock", "stats", "tip", "friends")) if (!order.contains(id)) order.add(id);
        for (String id : order) {
            if (y + 18 > midY + midH) break;
            addDrawableChild(new PkToggle(x, y, w - 24, 18, widgetName(id), null,
                    () -> PkConfig.get().lobbyWidgets.contains(id),
                    on -> {
                        List<String> list = PkConfig.get().lobbyWidgets;
                        if (on && !list.contains(id)) list.add(id);
                        if (!on) list.remove(id);
                        PkConfig.save();
                    }));
            PkButton up = new PkButton(x + w - 20, y + 1, 18, 16, "\u2191", PkButton.Style.GHOST, () -> {
                List<String> list = PkConfig.get().lobbyWidgets;
                int i = list.indexOf(id);
                if (i > 0) { list.remove(i); list.add(i - 1, id); PkConfig.save(); clearAndInit(); }
            });
            up.setTooltip(Tooltip.of(Text.literal("Move up")));
            up.active = PkConfig.get().lobbyWidgets.indexOf(id) > 0;
            addDrawableChild(up);
            y += 20;
        }
    }

    static String widgetName(String id) {
        return switch (id) {
            case "quickjoin" -> "Quick Join";
            case "news" -> "PK News";
            case "clock" -> "Clock";
            case "stats" -> "This session";
            case "tip" -> "Tip";
            case "friends" -> "Friends";
            default -> id;
        };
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

    private void loadServers() {
        servers.clear();
        for (BridgeMessages.QuickJoin q : PkClient.launcherServers()) {
            servers.add(new ServerInfo(q.name(), q.address(), ServerInfo.ServerType.OTHER));
        }
        try {
            ServerList list = new ServerList(client);
            list.loadFile();
            for (int i = 0; i < list.size() && servers.size() < 8; i++) {
                ServerInfo s = list.get(i);
                if (servers.stream().noneMatch(e -> e.address.equalsIgnoreCase(s.address))) servers.add(s);
            }
        } catch (Exception e) {
            PkClient.LOG.debug("Could not read saved servers", e);
        }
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
            ctx.fill(0, 0, this.width, this.height, Colors.withAlpha(PkTheme.background(), 0.62f));
            ctx.fill(0, 0, this.width, topH, Colors.withAlpha(PkTheme.background(), 0.5f));
            ctx.fill(0, this.height - bottomH, this.width, this.height, Colors.withAlpha(PkTheme.background(), 0.5f));
        } else {
            ctx.fill(0, 0, this.width, this.height, PkTheme.background());
        }
        TextRenderer tr = this.textRenderer;
        // top bar
        PkDraw.rect(ctx, 0, topH, this.width, 1, PkTheme.border());
        PkDraw.mark(ctx, leftX, 4, 12);
        PkDraw.text(ctx, tr, "PK CLIENT", leftX + 16, 6, PkTheme.text());
        int chipW = PkDraw.coinChip(ctx, tr, this.width - leftX, 3, PkClient.coinsText(), PkClient.coins() != null);
        String ver = "Minecraft " + PkClient.mcVersion() + " \u00b7 Fabric \u00b7 PK Client " + PkClient.version();
        int room = this.width - leftX - chipW - 8 - (leftX + 80);
        if (tr.getWidth(ver) > room) ver = "PK Client " + PkClient.version();
        if (tr.getWidth(ver) <= room) PkDraw.text(ctx, tr, ver, this.width - leftX - chipW - 8 - tr.getWidth(ver), 6, PkTheme.muted());
        // bottom bar line
        PkDraw.rect(ctx, 0, this.height - bottomH, this.width, 1, PkTheme.border());

        if (rightW < 60) return;
        drawHero(ctx, tr);
        if (editing) {
            PkDraw.text(ctx, tr, "Choose your lobby cards", rightX, midY + heroH + 6, PkTheme.muted());
        } else {
            for (Card c : cards) drawCard(ctx, tr, c);
            if (PkConfig.get().lobbyWidgets.isEmpty()) {
                PkDraw.textFit(ctx, tr, "No cards yet. Press Edit lobby to add some.", rightX, midY + heroH + 10, rightW, PkTheme.muted());
            }
        }
    }

    /** Panels let the world show through a little when the world background is on. */
    private static int glass() {
        return PkConfig.get().worldBackground ? Colors.withAlpha(PkTheme.panel(), 0.80f) : PkTheme.panel();
    }

    private void drawHero(DrawContext ctx, TextRenderer tr) {
        int x = rightX, y = midY, w = rightW, h = heroH;
        PkDraw.panel(ctx, x, y, w, h, glass());
        int stageW = Math.min(w / 3, (int) (h * 0.9));
        PkDraw.soft(ctx, x + 1, y + 1, stageW, h - 2, PkTheme.accent());
        int skinH = Math.max(32, ((h - 10) / 32) * 32);
        SkinView.draw(ctx, x + 1 + stageW / 2, y + h - 4, skinH);
        String name = SkinView.launcherName() != null ? SkinView.launcherName() : client.getSession().getUsername();
        int tx = x + stageW + 10;
        int tw = x + w - tx - 6;
        PkDraw.textFit(ctx, tr, "Playing as", tx, y + h / 2 - 14, tw, PkTheme.muted());
        PkDraw.textFit(ctx, tr, name, tx, y + h / 2 - 3, tw, PkTheme.text());
        String status = PkClient.launcherConnected() ? "Connected to PK Launcher" : "PK Client " + PkClient.version();
        PkDraw.textFit(ctx, tr, status, tx, y + h / 2 + 9, tw, PkTheme.muted());
    }

    private void drawCard(DrawContext ctx, TextRenderer tr, Card c) {
        PkDraw.panel(ctx, c.x, c.y, c.w, c.h, glass());
        PkDraw.textFit(ctx, tr, widgetName(c.id), c.x + 6, c.y + 5, c.w - 12, PkTheme.text());
        int bx = c.x + 6, by = c.y + 18, bw = c.w - 12;
        switch (c.id) {
            case "quickjoin" -> drawQuickJoin(ctx, tr, c);
            case "news" -> {
                List<BridgeMessages.NewsItem> news = PkClient.news();
                if (news.isEmpty()) {
                    PkDraw.textFit(ctx, tr, PkClient.launcherConnected() ? "No news right now." : "Open PK Launcher to see PK news.", bx, by, bw, PkTheme.muted());
                } else {
                    int lines = Math.max(1, (c.h - 20) / 11);
                    for (int i = 0; i < Math.min(lines, news.size()); i++) {
                        BridgeMessages.NewsItem n = news.get(i);
                        String date = n.date() == null || n.date().isEmpty() ? "" : n.date() + "  ";
                        int dw = tr.getWidth(date);
                        PkDraw.text(ctx, tr, date, bx, by + i * 11, PkTheme.muted());
                        PkDraw.textFit(ctx, tr, n.title(), bx + dw, by + i * 11, bw - dw, PkTheme.text());
                    }
                }
            }
            case "clock" -> {
                LocalDateTime now = LocalDateTime.now();
                PkDraw.text(ctx, tr, now.format(DateTimeFormatter.ofPattern("HH:mm")), bx, by, PkTheme.text());
                PkDraw.textFit(ctx, tr, now.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())), bx, by + 11, bw, PkTheme.muted());
            }
            case "stats" -> {
                long mins = (System.currentTimeMillis() - SESSION_START) / 60000;
                int mods = PkMenuScreen.userModCount();
                PkDraw.textFit(ctx, tr, "Open for " + (mins < 1 ? "under a minute" : mins + " min"), bx, by, bw, PkTheme.text());
                PkDraw.textFit(ctx, tr, mods + " mods loaded", bx, by + 11, bw, PkTheme.muted());
            }
            case "tip" -> {
                String tip = TIPS[(int) ((System.currentTimeMillis() / 12000) % TIPS.length)];
                List<net.minecraft.text.OrderedText> lines = tr.wrapLines(Text.literal(tip), bw);
                for (int i = 0; i < Math.min(lines.size(), Math.max(1, (c.h - 20) / 10)); i++) {
                    ctx.drawText(tr, lines.get(i), bx, by + i * 10, PkTheme.muted(), false);
                }
            }
            case "friends" -> PkDraw.textFit(ctx, tr, "Coming soon", bx, by, bw, PkTheme.muted());
            default -> { }
        }
    }

    private void drawQuickJoin(DrawContext ctx, TextRenderer tr, Card c) {
        if (servers.isEmpty()) {
            PkDraw.textFit(ctx, tr, "No saved servers yet. Add one in Multiplayer.", c.x + 6, c.y + 18, c.w - 12, PkTheme.muted());
            return;
        }
        int rows = Math.max(0, (c.h - 18) / 18);
        for (int i = 0; i < Math.min(rows, servers.size()); i++) {
            ServerInfo s = servers.get(i);
            int ry = c.y + 16 + i * 18;
            DynamicIcons.drawFavicon(ctx, s.address, s.getFavicon(), c.x + 6, ry + 3, 12);
            int textX = c.x + 22;
            int right = c.x + c.w - 38;
            String status;
            int statusColor = PkTheme.muted();
            switch (s.getStatus()) {
                case SUCCESSFUL -> {
                    status = s.players != null ? s.players.online() + "/" + s.players.max() + " \u00b7 " + s.ping + " ms" : s.ping + " ms";
                }
                case INCOMPATIBLE -> status = "Other version";
                case UNREACHABLE -> status = "Offline";
                default -> status = null;
            }
            int sw = status == null ? 36 : tr.getWidth(status);
            if (status == null) PkDraw.skeleton(ctx, right - sw - 4, ry + 5, sw, 7);
            else PkDraw.text(ctx, tr, status, right - sw - 4, ry + 5, statusColor);
            PkDraw.textFit(ctx, tr, s.name, textX, ry + 5, right - sw - 10 - textX, PkTheme.text());
        }
    }
}
