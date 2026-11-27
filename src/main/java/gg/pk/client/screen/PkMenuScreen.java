package gg.pk.client.screen;

import gg.pk.client.PkClient;
import gg.pk.client.bridge.PkBridge;
import gg.pk.client.config.ColorFilter;
import gg.pk.client.config.PkConfig;
import gg.pk.client.install.Discover;
import gg.pk.client.skins.SkinChanger;
import gg.pk.client.install.ModrinthInstaller;
import gg.pk.client.ui.PkFont;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.theme.ThemeBackground;
import gg.pk.client.ui.DynamicIcons;
import gg.pk.client.ui.Icons;
import gg.pk.client.ui.PkButton;
import gg.pk.client.ui.PkDraw;
import gg.pk.client.ui.PkSlider;
import gg.pk.client.ui.PkSwatch;
import gg.pk.client.ui.PkToggle;
import gg.pk.client.ui.SkinView;
import gg.pk.client.util.Colors;
import gg.pk.client.util.Ease;
import gg.pk.client.util.Search;
import gg.pk.client.visual.ColorFilterRenderer;
import gg.pk.client.visual.FrameStats;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.KeybindsScreen;
import net.minecraft.client.gui.screen.pack.PackScreen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** The PK Menu: one screen for everything, opened with Right Shift. */
public class PkMenuScreen extends Screen {
    public enum Page {
        HOME("Home", Icons.HOME, "Your game at a glance"),
        MODS("Mods", Icons.MODS, "Installed mods"),
        SHADERS("Shaders", Icons.SHADERS, "Shader packs and Iris"),
        PACKS("Resource Packs", Icons.PACKS, "Change how blocks and items look"),
        SKINS("Skins", Icons.SKINS, "Your skin"),
        ACCOUNTS("Accounts", Icons.ACCOUNTS, "Switch Minecraft accounts"),
        VISUALS("Visuals", Icons.VISUALS, "Colour filters and how the world looks"),
        PERFORMANCE("Performance", Icons.PERFORMANCE, "Real FPS and frame times"),
        HUD("HUD", Icons.HUD, "Move and style what's on screen"),
        PVP("PvP", Icons.PVP, "Keystrokes, CPS and more"),
        VOICE("Voice", Icons.VOICE, "Talk to players near you"),
        FRIENDS("Friends", Icons.FRIENDS, "Friends and parties"),
        SETTINGS("Settings", Icons.SETTINGS, "Colours, keys and screens");

        public final String title;
        public final int icon;
        public final String about;

        Page(String title, int icon, String about) {
            this.title = title;
            this.icon = icon;
            this.about = about;
        }
    }

    /** Searchable settings: label, extra words, page. */
    private record Entry(String label, String words, Page page) {}

    private static final List<Entry> SETTINGS_INDEX = List.of(
            new Entry("Classic Mojang loading screen", "splash loading screen mojang", Page.SETTINGS),
            new Entry("Classic title screen", "lobby home title menu", Page.SETTINGS),
            new Entry("Reduce motion", "animation motion calm", Page.SETTINGS),
            new Entry("Sync theme with PK Launcher", "theme launcher colours", Page.SETTINGS),
            new Entry("UI sounds", "click sound audio", Page.SETTINGS),
            new Entry("Moving world background", "background panorama blur lobby world", Page.SETTINGS),
            new Entry("Accent colour", "color colour theme red accent", Page.SETTINGS),
            new Entry("Background colour", "color colour theme dark background", Page.SETTINGS),
            new Entry("PK Menu key", "keybind right shift key controls", Page.SETTINGS),
            new Entry("Freelook on multiplayer servers", "freelook camera server safety allow", Page.SETTINGS),
            new Entry("Colour filter", "color filter vivid warm cool sepia mono night colour blind", Page.VISUALS),
            new Entry("Saturation", "color saturation", Page.VISUALS),
            new Entry("Contrast", "contrast", Page.VISUALS),
            new Entry("Brightness", "brightness gamma", Page.VISUALS),
            new Entry("FPS monitor", "fps frames lag 1% low frame time memory ram", Page.PERFORMANCE),
            new Entry("Install Iris shaders", "shaders iris sodium", Page.SHADERS),
            new Entry("Install voice chat", "voice mic simple voice chat proximity", Page.VOICE),
            new Entry("Party panel", "party chat friends mute deafen push to talk", Page.FRIENDS),
            new Entry("Open resource packs", "texture pack resource", Page.PACKS),
            new Entry("Theme Store", "theme store background retro arcade ocean desert snow halloween sakura end nether", Page.SETTINGS),
            new Entry("Crosshair editor", "crosshair aim dot circle colour hit colour block outline", Page.PVP),
            new Entry("Waypoints", "waypoints death beam marker coordinates", Page.PVP),
            new Entry("Chat tweaks", "chat timestamps stack copy mention", Page.PVP),
            new Entry("Lobby cards", "lobby widgets title edit cards", Page.SETTINGS)
    );

    private static Page lastPage = Page.HOME;
    private static ModrinthInstaller irisInstall;
    private static ModrinthInstaller voiceInstall;

    private final Screen parent;
    private Page page;
    private String query = "";
    private boolean searchFocused;
    private long openedAt;
    private int railScroll;
    private int contentScroll;
    private long statsAt;
    private int low1 = -1, low01 = -1;

    // layout
    private int wx, wy, ww, wh, headerH, railW, rowH, cx, cy, cw, ch;
    private boolean iconRail;
    private TextFieldWidget search;

    // content model: rows positioned relative to content top, widgets placed by builder
    private interface Op { void draw(DrawContext ctx, int x, int y, int w); }
    private record Row(int y, int h, Op op) {}
    private record Placed(ClickableWidget w, int relY) {}
    private final List<Row> rows = new ArrayList<>();
    private final List<Placed> placed = new ArrayList<>();
    private int cursor;

    public PkMenuScreen(Screen parent) { this(parent, null); }

    public PkMenuScreen(Screen parent, Page start) {
        super(Text.literal("PK Menu"));
        this.parent = parent;
        this.page = start != null ? start : lastPage;
    }

    // ---------------------------------------------------------------- layout

    @Override
    protected void init() {
        if (openedAt == 0) openedAt = System.currentTimeMillis();
        boolean small = this.width < 420 || this.height < 250;
        int m = small ? 4 : 12;
        ww = Math.min(this.width - 2 * m, 560);
        wh = Math.min(this.height - 2 * m, 340);
        wx = (this.width - ww) / 2;
        wy = (this.height - wh) / 2;
        headerH = 22;
        iconRail = ww < 380;
        railW = iconRail ? 24 : Math.min(124, Math.max(gg.pk.client.ui.PkFont.width(this.textRenderer, "Resource Packs") + 34, ww / 5));
        int pages = Page.values().length;
        int railAvail = wh - headerH - 6;
        rowH = Math.max(14, Math.min(18, railAvail / pages));
        cx = wx + railW + 10;
        cy = wy + headerH + 4;
        cw = wx + ww - 8 - cx;
        ch = wy + wh - 6 - cy;

        // header: search + close
        int sx = cx, sw = searchWidth();
        search = new TextFieldWidget(this.textRenderer, sx + 16, wy + 8, sw - 20, 10, Text.literal("Search"));
        search.setDrawsBackground(false);
        search.setMaxLength(48);
        search.setPlaceholder(Text.literal("Search pages, settings and mods").withColor(PkTheme.muted()));
        search.setText(query);
        search.setChangedListener(q -> {
            if (!q.equals(query)) {
                query = q;
                contentScroll = 0;
                searchFocused = true;
                clearAndInit();
            }
        });
        addDrawableChild(search);
        PkButton close = new PkButton(wx + ww - 20, wy + 4, 16, 16, "\u00d7", PkButton.Style.GHOST, this::close);
        close.setTooltip(Tooltip.of(Text.literal("Close (Esc)")));
        addDrawableChild(close);

        // rail
        int maxScroll = Math.max(0, pages * rowH - railAvail);
        railScroll = Math.max(0, Math.min(railScroll, maxScroll));
        for (int i = 0; i < pages; i++) {
            Page p = Page.values()[i];
            int y = wy + headerH + 2 + i * rowH - railScroll;
            PkButton b = new PkButton(wx + 4, y, railW - 4, rowH - 1, iconRail ? "" : p.title, PkButton.Style.RAIL, () -> openPage(p))
                    .icon(p.icon).selected(p == page && query.isEmpty());
            b.setMessage(Text.literal(p.title));
            if (iconRail) b.setTooltip(Tooltip.of(Text.literal(p.title)));
            b.visible = y >= wy + headerH && y + rowH <= wy + wh - 2;
            addDrawableChild(b);
        }

        // content
        rows.clear();
        placed.clear();
        discoverRefresh.clear();
        discoverField = null;
        discoverKind = null;
        cursor = 0;
        if (!query.isBlank()) buildSearch();
        else buildPage();
        int contentH = cursor;
        contentScroll = Math.max(0, Math.min(contentScroll, Math.max(0, contentH - ch)));
        for (Placed pw : placed) {
            int y = cy + pw.relY - contentScroll;
            pw.w.setY(y);
            pw.w.visible = y >= cy && y + pw.w.getHeight() <= cy + ch;
            addDrawableChild(pw.w);
        }
        for (Runnable r : discoverRefresh) r.run();
        if (discoverFocused && discoverField != null && discoverField.visible) {
            setFocused(discoverField);
            discoverField.setFocused(true);
        } else if (searchFocused) {
            setFocused(search);
            search.setFocused(true);
        }
    }

    private int searchWidth() {
        int chip = 9 + 4 + gg.pk.client.ui.PkFont.width(this.textRenderer, PkClient.coinsText()) + 10;
        return Math.max(60, cw - 20 - chip - 6);
    }

    private void openPage(Page p) {
        page = p;
        lastPage = p;
        query = "";
        searchFocused = false;
        contentScroll = 0;
        clearAndInit();
    }

    // builder helpers ------------------------------------------------------

    private void heading(String title, String sub) {
        TextRenderer tr = this.textRenderer;
        rows.add(new Row(cursor, 12, (ctx, x, y, w) -> PkDraw.textFit(ctx, tr, title, x, y + 2, w, PkTheme.text())));
        cursor += 13;
        if (sub != null) {
            List<net.minecraft.text.OrderedText> lines = tr.wrapLines(gg.pk.client.ui.PkFont.ui(sub), Math.max(40, cw - 4));
            int h = lines.size() * 10;
            rows.add(new Row(cursor, h, (ctx, x, y, w) -> {
                for (int i = 0; i < lines.size(); i++) ctx.drawText(tr, lines.get(i), x, y + i * 10, PkTheme.muted(), false);
            }));
            cursor += h + 1;
        }
        cursor += 5;
    }

    private void label(String text) { label(text, PkTheme.muted()); }

    private void label(String text, int color) {
        TextRenderer tr = this.textRenderer;
        List<net.minecraft.text.OrderedText> lines = tr.wrapLines(gg.pk.client.ui.PkFont.ui(text), Math.max(40, cw - 4));
        int h = lines.size() * 10;
        rows.add(new Row(cursor, h, (ctx, x, y, w) -> {
            for (int i = 0; i < lines.size(); i++) ctx.drawText(tr, lines.get(i), x, y + i * 10, color == PkTheme.MUTED ? PkTheme.muted() : color, false);
        }));
        cursor += h + 4;
    }

    private void section(String title) {
        TextRenderer tr = this.textRenderer;
        cursor += 4;
        rows.add(new Row(cursor, 10, (ctx, x, y, w) -> {
            PkDraw.text(ctx, tr, title.toUpperCase(Locale.ROOT), x, y, PkTheme.muted());
        }));
        cursor += 13;
    }

    private <T extends ClickableWidget> T widget(T w, int height) {
        w.setX(cx);
        w.setWidth(cw);
        w.setHeight(height);
        placed.add(new Placed(w, cursor));
        cursor += height + 3;
        return w;
    }

    private void custom(int height, Op op) {
        rows.add(new Row(cursor, height, op));
        cursor += height + 4;
    }

    private void buttonsRow(PkButton... buttons) {
        int x = cx;
        for (PkButton b : buttons) {
            int bw = Math.min(cw, gg.pk.client.ui.PkFont.width(this.textRenderer, b.getMessage().getString()) + 18 + (b.hasIcon() ? 14 : 0));
            if (x + bw > cx + cw && x > cx) { cursor += 19; x = cx; }
            b.setX(x);
            b.setWidth(bw);
            b.setHeight(16);
            placed.add(new Placed(b, cursor));
            x += bw + 4;
        }
        cursor += 19;
    }

    private PkToggle toggle(String label, String hint, java.util.function.BooleanSupplier get, java.util.function.Consumer<Boolean> set) {
        return widget(new PkToggle(0, 0, 0, 0, label, hint, get, v -> { set.accept(v); PkConfig.save(); }), hint != null ? 24 : 18);
    }

    // ---------------------------------------------------------------- pages

    private void buildPage() {
        switch (page) {
            case HOME -> buildHome();
            case MODS -> buildMods();
            case SHADERS -> buildShaders();
            case PACKS -> buildPacks();
            case SKINS -> buildSkins();
            case ACCOUNTS -> buildAccounts();
            case VISUALS -> buildVisuals();
            case PERFORMANCE -> buildPerformance();
            case HUD -> buildHud();
            case PVP -> buildPvp();
            case VOICE -> buildVoice();
            case FRIENDS -> buildFriends();
            case SETTINGS -> buildSettings();
        }
    }

    private void buildHud() {
        heading("HUD", "Live info on screen while you play. Hidden with F1 and when F3 is open.");
        if (client != null && client.player != null) {
            widget(new PkButton(0, 0, 0, 0, "Edit HUD layout", PkButton.Style.PRIMARY, () -> client.setScreen(new HudEditorScreen(this))).icon(Icons.HUD), 24);
        } else {
            label("Join a world to move HUD items around with the editor.");
        }
        section("Top left");
        toggle("FPS", "Frames per second, from the game", () -> PkConfig.get().hudFps, v -> PkConfig.get().hudFps = v);
        toggle("Coordinates", "X Y Z and which way you face", () -> PkConfig.get().hudCoords, v -> PkConfig.get().hudCoords = v);
        toggle("Ping", "On servers only", () -> PkConfig.get().hudPing, v -> PkConfig.get().hudPing = v);
        toggle("CPS", "Clicks per second, left | right", () -> PkConfig.get().hudCps, v -> PkConfig.get().hudCps = v);
        toggle("Speed", "How fast you move, blocks per second", () -> PkConfig.get().hudSpeed, v -> PkConfig.get().hudSpeed = v);
        toggle("Clock", "Your computer's time", () -> PkConfig.get().hudClock, v -> PkConfig.get().hudClock = v);
        toggle("Day counter", "Which Minecraft day it is", () -> PkConfig.get().hudDay, v -> PkConfig.get().hudDay = v);
        toggle("Biome", "The biome you're standing in", () -> PkConfig.get().hudBiome, v -> PkConfig.get().hudBiome = v);
        toggle("Memory", "How much memory the game uses", () -> PkConfig.get().hudMemory, v -> PkConfig.get().hudMemory = v);
        toggle("Server address", "On servers only", () -> PkConfig.get().hudServer, v -> PkConfig.get().hudServer = v);
        section("Top centre");
        toggle("Direction bar", "A compass strip with N E S W and exact degrees", () -> PkConfig.get().hudCompass, v -> PkConfig.get().hudCompass = v);
        section("Fights");
        toggle("Combo counter", "Hits in a row; ends when you get hit", () -> PkConfig.get().hudCombo, v -> PkConfig.get().hudCombo = v);
        toggle("Reach display", "How far your last hit was. Display only", () -> PkConfig.get().hudReach, v -> PkConfig.get().hudReach = v);
        toggle("Item counter", "Arrows and totems in your inventory", () -> PkConfig.get().hudItems, v -> PkConfig.get().hudItems = v);
        section("Right side");
        toggle("Potion effects", "With time left; replaces the vanilla icons", () -> PkConfig.get().hudPotions, v -> PkConfig.get().hudPotions = v);
        toggle("Armor and held item", "Durability left", () -> PkConfig.get().hudArmor, v -> PkConfig.get().hudArmor = v);
        toggle("Keystrokes", "W A S D, mouse buttons and jump, bottom right", () -> PkConfig.get().hudKeystrokes, v -> PkConfig.get().hudKeystrokes = v);
        section("Social");
        toggle("Party overlay", "Party members and recent launcher chat", () -> PkConfig.get().hudParty, v -> PkConfig.get().hudParty = v);
        section("Style");
        toggle("Dark backgrounds", "Off = text only", () -> PkConfig.get().hudBackground, v -> PkConfig.get().hudBackground = v);
        widget(new gg.pk.client.ui.PkSlider(0, 0, 0, 0, "HUD size", 50, 150, () -> PkConfig.get().hudScale,
                v -> { PkConfig.get().hudScale = v; PkConfig.save(); }, v -> v + "%"), 24);
    }

    private void buildPvp() {
        heading("PvP", "Tools for fights. Everything here is allowed on servers.");
        toggle("Keystrokes", "Shows the keys you press, bottom right", () -> PkConfig.get().hudKeystrokes, v -> PkConfig.get().hudKeystrokes = v);
        toggle("CPS", "Clicks per second in the HUD", () -> PkConfig.get().hudCps, v -> PkConfig.get().hudCps = v);
        toggle("Toggle sprint", "Press sprint once instead of holding it", () -> client.options.getSprintToggled().getValue(),
                v -> { client.options.getSprintToggled().setValue(v); client.options.write(); });
        toggle("Toggle sneak", "Press sneak once instead of holding it", () -> client.options.getSneakToggled().getValue(),
                v -> { client.options.getSneakToggled().setValue(v); client.options.write(); });
        section("Key sounds");
        toggle("Key sounds", "A soft sound for every key you press", () -> PkConfig.get().keySounds, v -> PkConfig.get().keySounds = v);
        toggle("Mouse clicks", "A click sound for mouse buttons too", () -> PkConfig.get().mouseSounds, v -> PkConfig.get().mouseSounds = v);
        widget(new PkButton(0, 0, 0, 0, "Sound: " + gg.pk.client.mods.KeySounds.label(PkConfig.get().keySoundPack), PkButton.Style.SECONDARY, () -> {
            PkConfig.get().keySoundPack = gg.pk.client.mods.KeySounds.next(PkConfig.get().keySoundPack);
            PkConfig.save();
            clearAndInit();
        }).icon(Icons.KEYBOARD), 24);
        widget(new gg.pk.client.ui.PkSlider(0, 0, 0, 0, "Key sound volume", 0, 100, () -> PkConfig.get().keySoundVolume,
                v -> { PkConfig.get().keySoundVolume = v; PkConfig.save(); }, v -> v + "%"), 24);
        section("Aim");
        widget(new PkButton(0, 0, 0, 0, "Crosshair, hit colour and block outline", PkButton.Style.PRIMARY,
                () -> client.setScreen(new CrosshairScreen(this))).icon(Icons.PVP), 24);
        section("Places and chat");
        widget(new PkButton(0, 0, 0, 0, "Waypoints and death marker", PkButton.Style.SECONDARY,
                () -> client.setScreen(new WaypointsScreen(this))).icon(Icons.COMPASS), 24);
        widget(new PkButton(0, 0, 0, 0, "Chat tweaks", PkButton.Style.SECONDARY,
                () -> client.setScreen(new ChatTweaksScreen(this))).icon(Icons.FRIENDS), 24);
        widget(new PkButton(0, 0, 0, 0, "Screenshots", PkButton.Style.SECONDARY,
                () -> client.setScreen(new ScreenshotsScreen(this))).icon(Icons.SEARCH), 24);
    }

    private void comingLater(Page p, String what, String version) {
        heading(p.title, p.about);
        label(what);
        label("Coming in " + version + ".", PkTheme.text());
    }

    private void buildHome() {
        String name = client.getSession().getUsername();
        heading("Welcome back, " + name, "PK Client " + PkClient.version() + " \u00b7 Minecraft " + PkClient.mcVersion() + " \u00b7 Fabric " + PkClient.loaderVersion());
        TextRenderer tr = this.textRenderer;
        custom(46, (ctx, x, y, w) -> {
            int half = (w - 6) / 2;
            statCard(ctx, tr, x, y, half, 46, "FPS now", String.valueOf(client.getCurrentFps()));
            statCard(ctx, tr, x + half + 6, y, w - half - 6, 46, "Playing", where());
        });
        custom(46, (ctx, x, y, w) -> {
            int half = (w - 6) / 2;
            statCard(ctx, tr, x, y, half, 46, "Mods loaded", String.valueOf(userMods().size()));
            statCard(ctx, tr, x + half + 6, y, w - half - 6, 46, "PK Launcher", launcherStatus());
        });
        custom(46, (ctx, x, y, w) -> statCard(ctx, tr, x, y, w, 46, "PK Coins",
                PkClient.coins() != null ? PkClient.coinsText() + " coins" : "Open PK Launcher to see your coins"));
        section("Quick settings");
        widget(new PkButton(0, 0, 0, 0, "Colour filter: " + ColorFilter.byId(PkConfig.get().colorFilter).label, PkButton.Style.SECONDARY, () -> {
            PkConfig.get().colorFilter = ColorFilter.byId(PkConfig.get().colorFilter).next().id;
            PkConfig.save();
            clearAndInit();
        }).icon(Icons.VISUALS), 18);
        toggle("Reduce motion", null, () -> PkConfig.get().reduceMotion, v -> PkConfig.get().reduceMotion = v);
        toggle("UI sounds", null, () -> PkConfig.get().uiSounds, v -> PkConfig.get().uiSounds = v);
        section("Go to");
        buttonsRow(
                new PkButton(0, 0, 0, 0, "Visuals", PkButton.Style.SECONDARY, () -> openPage(Page.VISUALS)).icon(Icons.VISUALS),
                new PkButton(0, 0, 0, 0, "Performance", PkButton.Style.SECONDARY, () -> openPage(Page.PERFORMANCE)).icon(Icons.PERFORMANCE),
                new PkButton(0, 0, 0, 0, "Voice", PkButton.Style.SECONDARY, () -> openPage(Page.VOICE)).icon(Icons.VOICE));
    }

    private void statCard(DrawContext ctx, TextRenderer tr, int x, int y, int w, int h, String title, String value) {
        PkDraw.panel(ctx, x, y, w, h);
        PkDraw.textFit(ctx, tr, title, x + 7, y + 8, w - 14, PkTheme.muted());
        PkDraw.textFit(ctx, tr, value, x + 7, y + 24, w - 14, PkTheme.text());
    }

    private String where() {
        if (client.world == null) return "Not in a world";
        if (client.isInSingleplayer()) return "Singleplayer";
        var entry = client.getCurrentServerEntry();
        return entry != null ? entry.address : "Multiplayer";
    }

    private static String launcherStatus() {
        PkBridge b = PkClient.bridge();
        if (b == null || b.state() == PkBridge.State.NOT_LAUNCHED_BY_PK) return "Not started from PK";
        return switch (b.state()) {
            case CONNECTED -> "Connected";
            case CONNECTING -> "Connecting";
            default -> "Reconnecting";
        };
    }

    public static int userModCount() { return userMods().size(); }

    private static List<ModContainer> userModsCache;

    /** Mods the player installed (not Minecraft, Java, the loader or Fabric API's internal pieces). Fixed for a session. */
    private static List<ModContainer> userMods() {
        if (userModsCache != null) return userModsCache;
        List<ModContainer> out = new ArrayList<>();
        for (ModContainer mc : FabricLoader.getInstance().getAllMods()) {
            String id = mc.getMetadata().getId();
            if (mc.getContainingMod().isPresent()) continue;            // bundled pieces (e.g. Fabric API modules)
            if (id.equals("minecraft") || id.equals("java") || id.equals("fabricloader") || id.equals("mixinextras")) continue;
            if (mc.getMetadata().getType().equals("builtin")) continue;
            if (mc.getMetadata().containsCustomValue("fabric-api:module-lifecycle")) continue; // Fabric API's own pieces
            out.add(mc);
        }
        out.sort(Comparator.comparing(m -> m.getMetadata().getName().toLowerCase(Locale.ROOT)));
        userModsCache = List.copyOf(out);
        return userModsCache;
    }

    private void buildMods() {
        List<ModContainer> mods = userMods();
        heading("Mods", mods.size() + " installed \u00b7 Fabric " + PkClient.mcVersion());
        TextRenderer tr = this.textRenderer;
        for (ModContainer mod : mods) {
            String name = mod.getMetadata().getName();
            String desc = mod.getMetadata().getDescription();
            String ver = mod.getMetadata().getVersion().getFriendlyString();
            custom(26, (ctx, x, y, w) -> {
                PkDraw.panel(ctx, x, y, w, 26);
                DynamicIcons.drawMod(ctx, mod, x + 5, y + 5, 16);
                int tx = x + 26;
                int vw = Math.min(gg.pk.client.ui.PkFont.width(tr, ver), w / 3);
                PkDraw.textFit(ctx, tr, name, tx, y + 4, w - (tx - x) - vw - 12, PkTheme.text());
                PkDraw.textFit(ctx, tr, ver, x + w - vw - 6, y + 4, vw, PkTheme.muted());
                PkDraw.textFit(ctx, tr, desc == null ? "" : desc.replace('\n', ' '), tx, y + 14, w - (tx - x) - 6, PkTheme.muted());
            });
            cursor -= 2;
        }
        cursor += 4;
        discover(Discover.Kind.MOD);
    }

    private void buildShaders() {
        heading("Shaders", Page.SHADERS.about);
        boolean iris = FabricLoader.getInstance().isModLoaded("iris");
        if (iris) {
            label("Iris is installed. Get a shader pack below, then press Pick to turn it on.", PkTheme.text());
            buttonsRow(new PkButton(0, 0, 0, 0, "Shader packs", PkButton.Style.SECONDARY, this::openShaderPicker));
            discover(Discover.Kind.SHADER);
            return;
        }
        label("Shaders need Iris (and Sodium). PK installs them from Modrinth, checks every file, and they turn on after a restart.");
        if (irisInstall == null) {
            irisInstall = new ModrinthInstaller(PkClient.version(), PkClient.mcVersion())
                    .add("sodium", "sodium", "Sodium", "needed for Iris")
                    .add("iris", "iris", "Iris Shaders", "runs shader packs");
        }
        plan(irisInstall, "To use shaders:", "Install all");
    }

    private void buildVoice() {
        heading("Voice", Page.VOICE.about);
        boolean svc = FabricLoader.getInstance().isModLoaded("voicechat");
        if (svc) {
            label("Voice chat is on. It works on servers and LAN worlds that run Simple Voice Chat.", PkTheme.text());
            section("Your voice keys");
            TextRenderer tr = this.textRenderer;
            for (KeyBinding kb : client.options.allKeys) {
                if (!kb.getCategory().toLowerCase(Locale.ROOT).contains("voice")) continue;
                String n = Text.translatable(kb.getTranslationKey()).getString();
                String k = kb.getBoundKeyLocalizedText().getString();
                custom(12, (ctx, x, y, w) -> {
                    int kw = gg.pk.client.ui.PkFont.width(tr, k);
                    PkDraw.textFit(ctx, tr, n, x, y + 2, w - kw - 10, PkTheme.text());
                    PkDraw.text(ctx, tr, k, x + w - kw, y + 2, PkTheme.muted());
                });
            }
            buttonsRow(new PkButton(0, 0, 0, 0, "Change keys", PkButton.Style.SECONDARY, () -> client.setScreen(new KeybindsScreen(this, client.options))));
            label("Mic picker, live level meter and per-player volume inside the PK Menu arrive in v0.4. PK Party Voice for any server comes later.");
            return;
        }
        label("Proximity voice uses Simple Voice Chat by henkelmax. PK installs the official build from Modrinth in one click. It turns on after a restart, and your mic stays off until you turn voice on.");
        if (voiceInstall == null) {
            voiceInstall = new ModrinthInstaller(PkClient.version(), PkClient.mcVersion())
                    .add("simple-voice-chat", "voicechat", "Simple Voice Chat", "proximity voice");
        }
        plan(voiceInstall, "To turn on voice:", "Install voice chat");
    }

    private void buildFriends() {
        heading("Friends", Page.FRIENDS.about);
        PkBridge bridge = PkClient.bridge();
        var party = PkClient.party();
        if (bridge == null || !bridge.isConnected()) {
            label("Open PK Launcher to connect friends and party features.");
        } else if (!bridge.hasFeature("party")) {
            label("Update PK Launcher to use the party panel.");
        } else if (!party.inParty()) {
            label("You're not in a party. Open PK Launcher → Party to start one.");
        } else {
            label("Your party · " + party.size() + "/" + party.max(), PkTheme.text());
            section("Members");
            TextRenderer tr = textRenderer;
            for (var member : party.members()) {
                custom(18, (ctx, x, y, w) -> {
                    String name = member.name() + (member.me() ? " (you)" : "") + (member.host() ? " · host" : "");
                    String status = member.speaking() ? "Speaking" : member.muted() ? "Muted" : member.micOff() ? "Mic off"
                            : member.deafened() ? "Deafened" : member.screen() ? "Sharing" : "Mic on";
                    int sw = PkFont.width(tr, status);
                    PkDraw.textFit(ctx, tr, name, x, y + 3, w - sw - 10, member.speaking() ? PkTheme.accent() : PkTheme.text());
                    PkDraw.text(ctx, tr, status, x + w - sw, y + 3, member.muted() ? 0xFFFF6B73 : PkTheme.muted());
                });
            }
            if (!party.chat().isEmpty()) {
                section("Recent party chat");
                for (var line : party.chat().subList(Math.max(0, party.chat().size() - 3), party.chat().size())) {
                    label("[PARTY] " + line.name() + ": " + line.body(), PkTheme.text());
                }
            }
        }
        buttonsRow(new PkButton(0, 0, 0, 0, "Open party panel", PkButton.Style.PRIMARY,
                () -> client.setScreen(new PartyScreen(this, false))).icon(Icons.VOICE));
        if (party.inParty() && bridge != null && bridge.hasFeature("party.chat")) {
            buttonsRow(new PkButton(0, 0, 0, 0, "Party chat", PkButton.Style.SECONDARY,
                    () -> client.setScreen(new PartyScreen(this, true))).icon(Icons.FRIENDS));
        }
        label("M mute · N deafen · V push to talk (hold) · P party panel · Y party chat", PkTheme.muted());
    }

    /** Plan view: the steps in plain words, live progress, one button. */
    private void plan(ModrinthInstaller inst, String title, String buttonLabel) {
        TextRenderer tr = this.textRenderer;
        int h = 14 + inst.steps().size() * 14 + 6;
        custom(h, (ctx, x, y, w) -> {
            PkDraw.panel(ctx, x, y, w, h);
            PkDraw.text(ctx, tr, title, x + 7, y + 6, PkTheme.text());
            int ry = y + 20;
            for (ModrinthInstaller.Step s : inst.steps()) {
                String mark;
                int color = PkTheme.muted();
                String right = "";
                switch (s.state) {
                    case ALREADY -> { mark = "\u2713"; right = "Already installed"; }
                    case DONE -> { mark = "\u2713"; color = PkTheme.accent(); right = "Ready after restart"; }
                    case CHECKING -> { mark = "\u2022"; right = "Checking"; }
                    case DOWNLOADING -> {
                        mark = "\u2022";
                        right = s.total > 0 ? ModrinthInstaller.size(s.bytes) + " of " + ModrinthInstaller.size(s.total) : ModrinthInstaller.size(s.bytes);
                    }
                    case FAILED -> { mark = "!"; color = 0xFFFF6B73; right = s.error == null ? "Failed" : s.error; }
                    default -> { mark = "\u2022"; right = s.reason; }
                }
                PkDraw.text(ctx, tr, mark, x + 9, ry, color);
                int rw = Math.min(gg.pk.client.ui.PkFont.width(tr, right), w / 2);
                PkDraw.textFit(ctx, tr, s.name, x + 20, ry, w - rw - 34, PkTheme.text());
                PkDraw.textFit(ctx, tr, right, x + w - rw - 7, ry, rw, s.state == ModrinthInstaller.StepState.FAILED ? 0xFFFF6B73 : PkTheme.muted());
                if (s.state == ModrinthInstaller.StepState.DOWNLOADING && s.total > 0) {
                    int bw = w - 28;
                    PkDraw.rect(ctx, x + 20, ry + 10, bw, 1, PkTheme.border());
                    PkDraw.rect(ctx, x + 20, ry + 10, (int) (bw * Math.min(1.0, s.bytes / (double) s.total)), 1, PkTheme.accent());
                }
                ry += 14;
            }
        });
        if (inst.nothingToDo()) return;
        if (inst.isFinished() && !inst.anyFailed()) {
            label("Installed. Restart the game to turn it on.", PkTheme.text());
            buttonsRow(new PkButton(0, 0, 0, 0, "Quit game", PkButton.Style.SECONDARY, client::scheduleStop));
            return;
        }
        PkButton go = new PkButton(0, 0, 0, 0, inst.isRunning() ? "Installing\u2026" : (inst.anyFailed() ? "Try again" : buttonLabel),
                PkButton.Style.PRIMARY, () -> { inst.start(); clearAndInit(); });
        go.active = !inst.isRunning();
        buttonsRow(go);
    }

    private String discoverSnapshot() {
        StringBuilder b = new StringBuilder();
        for (Discover.Kind k : Discover.Kind.values()) {
            Discover.Search sr = Discover.search(k);
            b.append(sr.loading).append(sr.hits.size()).append(sr.error != null);
        }
        return b.toString();
    }

    /** Discover: search Modrinth and install with one click, right inside the page. */
    private void discover(Discover.Kind kind) {
        TextRenderer tr = this.textRenderer;
        Discover.Search sr = Discover.search(kind);
        discoverKind = kind;
        if (sr.hits.isEmpty() && !sr.loading && sr.error == null && sr.query.isEmpty() && discoverPending == null) {
            sr.run("", PkClient.mcVersion(), () -> client.execute(() -> { if (client.currentScreen == this) clearAndInit(); }));
        }
        section("Get more from Modrinth");
        // search box
        int boxY = cursor;
        custom(18, (ctx, x, y, w) -> {
            PkDraw.panel(ctx, x, y, w, 18, PkTheme.panelRaised());
            PkDraw.icon(ctx, Icons.SEARCH, x + 5, y + 4, 9, PkTheme.muted());
        });
        TextFieldWidget f = new TextFieldWidget(tr, cx + 18, 0, cw - 24, 10, Text.literal("Search Modrinth"));
        f.setDrawsBackground(false);
        f.setMaxLength(60);
        f.setText(discoverPending != null ? discoverPending : sr.query);
        f.setPlaceholder(Text.literal("Search " + kind.title.toLowerCase(Locale.ROOT) + " on Modrinth").withColor(PkTheme.muted()));
        f.setChangedListener(t -> { discoverPending = t; discoverTypedAt = System.currentTimeMillis(); discoverFocused = true; });
        f.setX(cx + 18);
        placed.add(new Placed(f, boxY + 5));
        discoverField = f;

        if (sr.loading && sr.hits.isEmpty()) {
            for (int i = 0; i < 3; i++) custom(30, (ctx, x, y, w) -> PkDraw.skeleton(ctx, x, y, w, 30));
            return;
        }
        if (sr.error != null) {
            label(sr.error, 0xFFFF6B73);
            buttonsRow(new PkButton(0, 0, 0, 0, "Try again", PkButton.Style.SECONDARY,
                    () -> sr.run(sr.query, PkClient.mcVersion(), () -> client.execute(() -> { if (client.currentScreen == this) clearAndInit(); }))));
            return;
        }
        if (sr.hits.isEmpty()) {
            label(sr.loading ? "Searching\u2026" : "Nothing found for Minecraft " + PkClient.mcVersion() + ". Try another word.");
            return;
        }
        if (kind == Discover.Kind.SHADER && !FabricLoader.getInstance().isModLoaded("iris")) {
            label("Shader packs need Iris. Install it above first, then pick a pack here.");
        }
        label(sr.query.isEmpty() ? "Most downloaded for Minecraft " + PkClient.mcVersion() : "Results for \u201c" + sr.query + "\u201d");
        cursor -= 2;
        for (Discover.Hit hit : sr.hits) {
            int rowY = cursor;
            int bw = 62;
            custom(32, (ctx, x, y, w) -> {
                PkDraw.panel(ctx, x, y, w, 32);
                DynamicIcons.drawUrl(ctx, hit.iconUrl(), x + 6, y + 6, 20);
                int tx = x + 32, tw = w - (tx - x) - bw - 12;
                String by = (hit.author() != null ? "by " + hit.author() + " \u00b7 " : "") + Discover.downloads(hit.downloads()) + " downloads";
                int titleW = Math.min(PkFont.width(tr, hit.title()), tw);
                PkDraw.textFit(ctx, tr, hit.title(), tx, y + 5, tw, PkTheme.text());
                PkDraw.textFit(ctx, tr, by, tx + titleW + 6, y + 5, tw - titleW - 6, PkTheme.muted());
                Discover.Status st = Discover.status(hit.id());
                String line = hit.description() == null ? "" : hit.description();
                int lineColor = PkTheme.muted();
                if (st.state == Discover.State.WORKING && st.total > 0) {
                    line = "Downloading " + ModrinthInstaller.size(st.bytes) + " of " + ModrinthInstaller.size(st.total);
                    PkDraw.rect(ctx, tx, y + 27, tw, 1, PkTheme.border());
                    PkDraw.rect(ctx, tx, y + 27, (int) (tw * Math.min(1.0, st.bytes / (double) st.total)), 1, PkTheme.accent());
                } else if (st.state == Discover.State.WORKING) {
                    line = st.message == null ? "Checking" : st.message;
                } else if (st.state == Discover.State.FAILED) {
                    line = st.message; lineColor = 0xFFFF6B73;
                } else if (st.state == Discover.State.DONE) {
                    line = st.message; lineColor = PkTheme.accent();
                }
                PkDraw.textFit(ctx, tr, line, tx, y + 17, tw, lineColor);
            });
            cursor -= 2;
            PkButton b = new PkButton(0, 0, 0, 0, "Install", PkButton.Style.PRIMARY, null) {
                @Override
                public void onPress() {
                    Discover.Status st = Discover.status(hit.id());
                    if (st.state == Discover.State.DONE && kind == Discover.Kind.PACK && st.file != null) {
                        usePack(st.file);
                    } else if (st.state == Discover.State.DONE && kind == Discover.Kind.MOD) {
                        client.scheduleStop();
                    } else if (st.state == Discover.State.DONE && kind == Discover.Kind.SHADER) {
                        openShaderPicker();
                    } else {
                        Discover.install(kind, hit, PkClient.mcVersion());
                    }
                }
            };
            b.setX(cx + cw - bw - 6);
            b.setWidth(bw);
            b.setHeight(16);
            placed.add(new Placed(b, rowY + 8));
            discoverRefresh.add(() -> {
                Discover.Status st = Discover.status(hit.id());
                switch (st.state) {
                    case WORKING -> { b.setMessage(Text.literal("\u2026")); b.active = false; b.style(PkButton.Style.SECONDARY); }
                    case FAILED -> { b.setMessage(Text.literal("Try again")); b.active = true; b.style(PkButton.Style.SECONDARY); }
                    case DONE -> {
                        b.active = true;
                        b.style(PkButton.Style.SECONDARY);
                        b.setMessage(Text.literal(switch (kind) { case PACK -> "Use now"; case MOD -> "Restart"; case SHADER -> "Pick"; }));
                        b.setTooltip(Tooltip.of(Text.literal(switch (kind) {
                            case PACK -> "Turn this pack on now";
                            case MOD -> "Quit the game so the mod loads next time";
                            case SHADER -> "Open Iris shader packs";
                        })));
                    }
                    default -> { b.setMessage(Text.literal("Install")); b.active = true; b.style(PkButton.Style.PRIMARY); }
                }
            });
        }
        label("From modrinth.com. Files are matched to your version and checked before they are kept.");
    }

    /** Turns a pack from the resourcepacks folder on, on top of the others, and reloads. */
    private void usePack(String file) {
        var manager = client.getResourcePackManager();
        manager.scanPacks();
        String id = "file/" + file;
        if (manager.getProfile(id) == null) return;
        List<String> enabled = new ArrayList<>(manager.getEnabledIds());
        if (!enabled.contains(id)) {
            enabled.add(id);
            manager.setEnabledProfiles(enabled);
            client.options.refreshResourcePacks(manager);
        }
    }

    private void openShaderPicker() {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object inst = api.getMethod("getInstance").invoke(null);
            Object screen = api.getMethod("openMainIrisScreenObj", Object.class).invoke(inst, this);
            if (screen instanceof Screen s) client.setScreen(s);
        } catch (Throwable t) {
            Util.getOperatingSystem().open(FabricLoader.getInstance().getGameDir().resolve("shaderpacks").toFile());
        }
    }

    private void buildPacks() {
        heading("Resource Packs", Page.PACKS.about);
        label("Packs apply right away, no restart needed.");
        buttonsRow(
                new PkButton(0, 0, 0, 0, "Choose packs", PkButton.Style.PRIMARY, () -> client.setScreen(new PackScreen(
                        client.getResourcePackManager(),
                        manager -> { client.options.refreshResourcePacks(manager); client.setScreen(this); },
                        client.getResourcePackDir(), Text.translatable("resourcePack.title")))).icon(Icons.PACKS),
                new PkButton(0, 0, 0, 0, "Open packs folder", PkButton.Style.SECONDARY,
                        () -> Util.getOperatingSystem().open(client.getResourcePackDir())));
        discover(Discover.Kind.PACK);
    }

    // skin changer state
    private boolean skinSlim = false;
    private boolean skinSlimSet;
    private String skinStatus;
    private boolean skinStatusBad;
    private boolean skinBusy;

    private void buildSkins() {
        heading("Skins", "Change your skin. Uploads go to your Minecraft account, so everyone sees them.");
        if (!skinSlimSet) { skinSlim = SkinView.slim(); skinSlimSet = true; }
        TextRenderer tr = this.textRenderer;
        boolean online = SkinChanger.canUpload();
        custom(84, (ctx, x, y, w) -> {
            PkDraw.panel(ctx, x, y, w, 84);
            gg.pk.client.ui.Round.fill(ctx, x + 1, y + 1, 70, 82, 4, PkTheme.accent());
            SkinView.draw(ctx, x + 36, y + 78, 64);
            String n = SkinView.launcherName() != null ? SkinView.launcherName() : client.getSession().getUsername();
            PkFont.drawBold(ctx, tr, n, x + 80, y + 10, PkTheme.text());
            PkDraw.textFit(ctx, tr, SkinView.source(), x + 80, y + 22, w - 86, PkTheme.muted());
            PkDraw.textFit(ctx, tr, (skinSlim ? "Slim arms" : "Classic arms"), x + 80, y + 34, w - 86, PkTheme.muted());
            if (skinStatus != null) {
                PkDraw.textFit(ctx, tr, skinStatus, x + 80, y + 64, w - 86, skinStatusBad ? 0xFFFF6B73 : PkTheme.accent());
            } else if (!online) {
                PkDraw.textFit(ctx, tr, "Offline account: skins can be tried on, not uploaded.", x + 80, y + 64, w - 86, PkTheme.muted());
            }
        });
        PkButton upload = new PkButton(0, 0, 0, 0, skinBusy ? "Uploading\u2026" : (online ? "Upload a skin" : "Try on a skin"),
                PkButton.Style.PRIMARY, this::chooseSkin).icon(Icons.SKINS);
        upload.active = !skinBusy;
        PkButton classic = new PkButton(0, 0, 0, 0, "Classic", skinSlim ? PkButton.Style.SECONDARY : PkButton.Style.PRIMARY,
                () -> { skinSlim = false; clearAndInit(); });
        PkButton slim = new PkButton(0, 0, 0, 0, "Slim", skinSlim ? PkButton.Style.PRIMARY : PkButton.Style.SECONDARY,
                () -> { skinSlim = true; clearAndInit(); });
        classic.setTooltip(Tooltip.of(Text.literal("4 pixel arms (Steve)")));
        slim.setTooltip(Tooltip.of(Text.literal("3 pixel arms (Alex)")));
        buttonsRow(upload, classic, slim);
        if (online) {
            PkButton reset = new PkButton(0, 0, 0, 0, "Back to default skin", PkButton.Style.GHOST, () -> {
                skinBusy = true;
                skinStatus = "Resetting\u2026";
                skinStatusBad = false;
                SkinChanger.reset(err -> client.execute(() -> {
                    skinBusy = false;
                    skinStatus = err == null ? "Default skin is back. Rejoin a world to see it everywhere." : err;
                    skinStatusBad = err != null;
                    if (err == null) SkinView.clearLocalSkin();
                    if (client.currentScreen == this) clearAndInit();
                }));
                clearAndInit();
            });
            reset.active = !skinBusy;
            buttonsRow(reset);
        }

        java.util.List<SkinChanger.Saved> lib = SkinChanger.library();
        section("Your skins");
        if (lib.isEmpty()) {
            label("Skins you upload or try on are kept here, so you can switch back in one click.");
            return;
        }
        int size = 30, gap = 6;
        int perRow = Math.max(1, (cw + gap) / (size + 14 + gap));
        int cellW = (cw - (perRow - 1) * gap) / perRow;
        for (int i = 0; i < lib.size(); i += perRow) {
            int rowY = cursor;
            for (int j = 0; j < perRow && i + j < lib.size(); j++) {
                SkinChanger.Saved sv = lib.get(i + j);
                int cxx = cx + j * (cellW + gap);
                PkButton b = new PkButton(cxx, 0, cellW, 40, "", PkButton.Style.SECONDARY, () -> applySaved(sv)) {
                    @Override
                    protected void renderWidget(DrawContext ctx, int mx, int my, float d) {
                        super.renderWidget(ctx, mx, my, d);
                        SkinView.faceFromFile(ctx, sv.file(), sv.hash(), getX() + (getWidth() - 22) / 2, getY() + 5, 22);
                        String t = sv.slim() ? "Slim" : "Classic";
                        PkFont.draw(ctx, tr, t, getX() + (getWidth() - PkFont.width(tr, t)) / 2, getY() + 29, PkTheme.muted());
                    }
                };
                b.setTooltip(Tooltip.of(Text.literal(online ? "Use this skin" : "Try on this skin")));
                b.active = !skinBusy;
                placed.add(new Placed(b, rowY));
            }
            cursor += 40 + gap;
        }
        buttonsRow(new PkButton(0, 0, 0, 0, "Open skins folder", PkButton.Style.GHOST,
                () -> { try { java.nio.file.Files.createDirectories(SkinChanger.libraryDir()); } catch (Exception ignored) { }
                        Util.getOperatingSystem().open(SkinChanger.libraryDir().toFile()); }));
    }

    private void chooseSkin() {
        java.nio.file.Path file = SkinChanger.pickFile();
        if (file == null) return;
        useSkinFile(file);
    }

    /** Drop a skin PNG on the Skins page: same checks and upload as Upload a skin. */
    @Override
    public void onFilesDropped(List<java.nio.file.Path> paths) {
        if (page != Page.SKINS || !query.isBlank() || skinBusy) return;
        for (java.nio.file.Path p : paths) {
            if (p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")) { useSkinFile(p); return; }
        }
    }

    private void useSkinFile(java.nio.file.Path file) {
        byte[] png;
        try {
            png = java.nio.file.Files.readAllBytes(file);
        } catch (Exception e) {
            skinStatus = "Couldn't read that file.";
            skinStatusBad = true;
            clearAndInit();
            return;
        }
        String bad = SkinChanger.check(png);
        if (bad != null) {
            skinStatus = bad;
            skinStatusBad = true;
            clearAndInit();
            return;
        }
        try {
            SkinChanger.save(png, skinSlim);
        } catch (Exception ignored) {
            // the library is a convenience; the upload still goes ahead
        }
        useSkin(png, skinSlim);
    }

    private void applySaved(SkinChanger.Saved sv) {
        try {
            byte[] png = java.nio.file.Files.readAllBytes(sv.file());
            skinSlim = sv.slim();
            useSkin(png, sv.slim());
        } catch (Exception e) {
            skinStatus = "That skin file is gone.";
            skinStatusBad = true;
            clearAndInit();
        }
    }

    private void useSkin(byte[] png, boolean slim) {
        String name = client.getSession().getUsername();
        // Started from PK Launcher: let the launcher apply it (official Minecraft Services API, launcher's skin
        // library stays in sync, new skin pushed back over the bridge). OWNER RULE: DO NOT REMOVE the PK Client
        // repo, its code, or its launcher integration.
        if (PkClient.bridge() != null && PkClient.bridge().hasFeature("skin.apply")) {
            skinBusy = true;
            skinStatus = "Changing your skin in PK Launcher\u2026";
            skinStatusBad = false;
            clearAndInit();
            PkClient.applySkin(png, slim, err -> {
                skinBusy = false;
                if (err == null) {
                    SkinView.setLocalSkin(png, slim, name, "New skin, applied by PK Launcher");
                    skinStatus = "Done. Other players see it after you rejoin.";
                    skinStatusBad = false;
                } else {
                    skinStatus = err;
                    skinStatusBad = true;
                }
                if (client.currentScreen == this) clearAndInit();
            });
            return;
        }
        if (!SkinChanger.canUpload()) {
            SkinView.setLocalSkin(png, slim, name, "Trying on (only you see this)");
            skinStatus = "Trying it on. Sign in with Microsoft in PK Launcher to upload it.";
            skinStatusBad = false;
            clearAndInit();
            return;
        }
        skinBusy = true;
        skinStatus = "Uploading\u2026";
        skinStatusBad = false;
        clearAndInit();
        SkinChanger.upload(png, slim, err -> client.execute(() -> {
            skinBusy = false;
            if (err == null) {
                SkinView.setLocalSkin(png, slim, name, "New skin, uploaded to your account");
                skinStatus = "Done. Other players see it after you rejoin.";
                skinStatusBad = false;
            } else {
                skinStatus = err;
                skinStatusBad = true;
            }
            if (client.currentScreen == this) clearAndInit();
        }));
    }

    private void buildAccounts() {
        heading("Accounts", Page.ACCOUNTS.about);
        label("Playing as " + client.getSession().getUsername() + " in this game.", PkTheme.text());
        PkBridge b = PkClient.bridge();
        if (b == null || !b.hasFeature("account.list")) {
            label(b != null && b.isConnected() ? "Update PK Launcher to switch accounts from here." : "Open PK Launcher to use this.");
            return;
        }
        List<gg.pk.client.bridge.BridgeMessages.Account> list = PkClient.accounts();
        if (list.isEmpty()) {
            label("No accounts saved in PK Launcher yet. Add one in PK Launcher \u2192 Accounts.");
            return;
        }
        section("Saved in PK Launcher");
        for (gg.pk.client.bridge.BridgeMessages.Account a : list) {
            String type = "microsoft".equalsIgnoreCase(a.type()) ? "Microsoft" : a.type().isBlank() ? "Account" : "Offline";
            PkButton row = new PkButton(0, 0, 0, 0, a.name(), a.active() ? PkButton.Style.SECONDARY : PkButton.Style.GHOST,
                    () -> { PkClient.switchAccount(a.uuid()); clearAndInit(); })
                    .icon(Icons.ACCOUNTS).subtitle(a.active() ? type + " \u00b7 Active in PK Launcher" : type + " \u00b7 Switch");
            row.active = !a.active() && !PkClient.accountSwitchPending() && b.hasFeature("account.switch");
            widget(row, 24);
        }
        if (PkClient.accountStatus() != null) label(PkClient.accountStatus(), PkTheme.text());
        if (PkClient.relaunchNeeded()) label("PK Launcher will offer to restart the game with the new account.");
        else label("Switching takes effect after the game restarts. PK Launcher handles the sign-in; no password goes through the game.");
    }

    private void buildVisuals() {
        heading("Visuals", "Changes the world only. Your HUD and menus stay the same.");
        section("Colour filter");
        TextRenderer tr = this.textRenderer;
        int perRow = Math.max(1, (cw + 4) / 96);
        int bw = (cw - (perRow - 1) * 4) / perRow;
        ColorFilter[] all = ColorFilter.values();
        for (int i = 0; i < all.length; i += perRow) {
            for (int j = 0; j < perRow && i + j < all.length; j++) {
                ColorFilter f = all[i + j];
                PkButton b = new PkButton(cx + j * (bw + 4), 0, bw, 16, f.label,
                        f.id.equals(PkConfig.get().colorFilter) ? PkButton.Style.PRIMARY : PkButton.Style.SECONDARY, () -> {
                    PkConfig.get().colorFilter = f.id;
                    PkConfig.save();
                    clearAndInit();
                });
                placed.add(new Placed(b, cursor));
            }
            cursor += 19;
        }
        section("Fine tune");
        widget(new PkSlider(0, 0, 0, 0, "Saturation", 0, 200, () -> PkConfig.get().filterSaturation,
                v -> { PkConfig.get().filterSaturation = v; PkConfig.save(); }, v -> v + "%"), 18);
        widget(new PkSlider(0, 0, 0, 0, "Contrast", 50, 150, () -> PkConfig.get().filterContrast,
                v -> { PkConfig.get().filterContrast = v; PkConfig.save(); }, v -> v + "%"), 18);
        widget(new PkSlider(0, 0, 0, 0, "Brightness", 50, 150, () -> PkConfig.get().filterBrightness,
                v -> { PkConfig.get().filterBrightness = v; PkConfig.save(); }, v -> v + "%"), 18);
        buttonsRow(new PkButton(0, 0, 0, 0, "Reset", PkButton.Style.SECONDARY, () -> {
            PkConfig c = PkConfig.get();
            c.colorFilter = "none";
            c.filterSaturation = 100;
            c.filterContrast = 100;
            c.filterBrightness = 100;
            PkConfig.save();
            clearAndInit();
        }));
        if (client.world == null) label("Join a world to see the filter.");
        else if (ColorFilterRenderer.isActive()) label("Filter on.", PkTheme.text());
        section("Coming next");
        label("Motion blur and particle controls arrive in the next updates. Zoom and Fullbright are on the Mods tab.");
    }

    private void buildPerformance() {
        heading("Performance", "Real numbers from this PC. Nothing here is estimated.");
        TextRenderer tr = this.textRenderer;
        custom(46, (ctx, x, y, w) -> {
            refreshLows();
            int third = (w - 12) / 3;
            statCard(ctx, tr, x, y, third, 46, "FPS now", String.valueOf(client.getCurrentFps()));
            statCard(ctx, tr, x + third + 6, y, third, 46, "1% low", low1 < 0 ? "Measuring" : String.valueOf(low1));
            statCard(ctx, tr, x + 2 * (third + 6), y, w - 2 * (third + 6), 46, "0.1% low", low01 < 0 ? "Measuring" : String.valueOf(low01));
        });
        custom(58, (ctx, x, y, w) -> {
            PkDraw.panel(ctx, x, y, w, 58);
            PkDraw.text(ctx, tr, "Frame time", x + 7, y + 5, PkTheme.muted());
            int gx = x + 7, gy = y + 16, gw = w - 14, gh = 36;
            PkDraw.rect(ctx, gx, gy + gh - 1, gw, 1, PkTheme.border());
            int n = Math.min(gw, FrameStats.samples());
            float worst = 1f;
            for (int i = 0; i < n; i++) worst = Math.max(worst, FrameStats.frameMs(i));
            float scale = Math.max(33.4f, worst);
            for (int i = 0; i < n; i++) {
                float ms = FrameStats.frameMs(i);
                int bh = Math.max(1, Math.min(gh, Math.round(ms / scale * gh)));
                ctx.fill(gx + gw - 1 - i, gy + gh - bh, gx + gw - i, gy + gh, ms > 33.4f ? 0xFFFF6B73 : PkTheme.accent());
            }
            String peak = String.format(Locale.ROOT, "worst %.1f ms", worst);
            PkDraw.text(ctx, tr, peak, x + w - 7 - gg.pk.client.ui.PkFont.width(tr, peak), y + 5, PkTheme.muted());
        });
        custom(46, (ctx, x, y, w) -> {
            Runtime rt = Runtime.getRuntime();
            long used = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
            long max = rt.maxMemory() / (1024 * 1024);
            int half = (w - 6) / 2;
            statCard(ctx, tr, x, y, half, 46, "Memory", used + " / " + max + " MB");
            statCard(ctx, tr, x + half + 6, y, w - half - 6, 46, "Render distance", client.options.getViewDistance().getValue() + " chunks");
        });
        section("FPS Boost");
        label("One click installs the official performance mods from Modrinth. PK checks every file and they turn on after a restart. Results depend on your PC.");
        buttonsRow(
                new PkButton(0, 0, 0, 0, "Light: Sodium + Lithium", boostPreset == 1 ? PkButton.Style.PRIMARY : PkButton.Style.SECONDARY, () -> { boostPreset = 1; boostInstall = null; clearAndInit(); }),
                new PkButton(0, 0, 0, 0, "Ultra: all five", boostPreset == 2 ? PkButton.Style.PRIMARY : PkButton.Style.SECONDARY, () -> { boostPreset = 2; boostInstall = null; clearAndInit(); }));
        if (boostPreset > 0) {
            if (boostInstall == null) {
                boostInstall = new ModrinthInstaller(PkClient.version(), PkClient.mcVersion())
                        .add("sodium", "sodium", "Sodium", "faster rendering")
                        .add("lithium", "lithium", "Lithium", "faster game logic");
                if (boostPreset == 2) {
                    boostInstall.add("ferrite-core", "ferritecore", "FerriteCore", "less memory")
                            .add("immediatelyfast", "immediatelyfast", "ImmediatelyFast", "faster HUD and text")
                            .add("entityculling", "entityculling", "Entity Culling", "skips hidden entities");
                }
            }
            plan(boostInstall, boostPreset == 2 ? "Ultra FPS Boost:" : "Light FPS Boost:", "Install");
        }
    }

    private static int boostPreset;
    private static ModrinthInstaller boostInstall;

    private void refreshLows() {
        long now = System.currentTimeMillis();
        if (now - statsAt < 500) return;
        statsAt = now;
        low1 = FrameStats.lowFps(0.01);
        low01 = FrameStats.lowFps(0.001);
    }

    /** Theme picker: live previews of every animated pixel background. */
    private void themePicker() {
        section("Menu theme");
        buttonsRow(new PkButton(0, 0, 0, 0, "Open Theme Store", PkButton.Style.PRIMARY, () -> client.setScreen(new ThemeStoreScreen(this))).icon(Icons.VISUALS));
        toggle("Menu colours follow the theme", "Buttons and panels take the theme's colours", () -> PkConfig.get().themeColours, v -> PkConfig.get().themeColours = v);
        ThemeBackground.Theme[] all = ThemeBackground.Theme.values();
        int gap = 6;
        int perRow = cw >= 300 ? 3 : 2;
        int tw = (cw - (perRow - 1) * gap) / perRow, th = Math.max(52, tw * 9 / 16);
        TextRenderer tr = this.textRenderer;
        for (int i = 0; i < all.length; i += perRow) {
            int rowY = cursor;
            for (int j = 0; j < perRow && i + j < all.length; j++) {
                ThemeBackground.Theme t = all[i + j];
                PkButton b = new PkButton(cx + j * (tw + gap), 0, tw, th + 14, "", PkButton.Style.GHOST, () -> {
                    PkConfig.get().menuTheme = t.id;
                    PkConfig.save();
                    clearAndInit();
                }) {
                    @Override
                    protected void renderWidget(DrawContext ctx, int mx, int my, float d) {
                        int x = getX(), y = getY();
                        boolean sel = ThemeBackground.current() == t;
                        ctx.enableScissor(x, y, x + tw, y + th);
                        if (t == ThemeBackground.Theme.WORLD) {
                            ctx.fill(x, y, x + tw, y + th, 0xFF2A3B4F);
                            ctx.fill(x, y + th * 2 / 3, x + tw, y + th, 0xFF3F6B2C);
                            ctx.fill(x, y + th * 2 / 3, x + tw, y + th * 2 / 3 + 2, 0xFF5D9B3A);
                        } else {
                            ThemeBackground.render(ctx, t, x, y, tw, th, ThemeBackground.time());
                        }
                        ctx.disableScissor();
                        gg.pk.client.ui.Round.outline(ctx, x, y, tw, th, 3, sel ? PkTheme.accent() : (isHovered() ? 0xFF6B6F78 : PkTheme.border()));
                        if (sel) gg.pk.client.ui.Round.outline(ctx, x + 1, y + 1, tw - 2, th - 2, 2, PkTheme.accent());
                        PkDraw.textFit(ctx, tr, t.title, x + 1, y + th + 3, tw - 2, sel ? PkTheme.text() : PkTheme.muted());
                    }
                };
                b.setTooltip(Tooltip.of(Text.literal(t.about)));
                placed.add(new Placed(b, rowY));
            }
            cursor += th + 14 + gap;
        }
    }

    private void buildSettings() {
        heading("Settings", Page.SETTINGS.about);
        themePicker();
        section("Screens");
        toggle("Classic Mojang loading screen", "Use Mojang's red loading screen", () -> PkConfig.get().classicLoadingScreen, v -> PkConfig.get().classicLoadingScreen = v);
        toggle("Classic pause menu", "Use the vanilla pause menu instead of the PK one", () -> PkConfig.get().classicPauseScreen, v -> PkConfig.get().classicPauseScreen = v);
        toggle("Classic title screen", "Use the vanilla title screen instead of the PK lobby", () -> PkConfig.get().classicTitleScreen, v -> PkConfig.get().classicTitleScreen = v);
        section("Look and feel");
        toggle("Reduce motion", "Turn off animations", () -> PkConfig.get().reduceMotion, v -> PkConfig.get().reduceMotion = v);
        toggle("UI sounds", "Quiet clicks in PK screens", () -> PkConfig.get().uiSounds, v -> PkConfig.get().uiSounds = v);
        toggle("Sync theme with PK Launcher", PkClient.launcherConnected() ? "Using your launcher theme" : "Open PK Launcher to sync",
                () -> PkConfig.get().syncThemeWithLauncher, v -> PkConfig.get().syncThemeWithLauncher = v);

        section("Accent colour");
        swatches(PkTheme.ACCENT_SWATCHES, () -> PkConfig.get().customAccent, v -> PkConfig.get().customAccent = v);
        section("Background colour");
        swatches(PkTheme.BACKGROUND_SWATCHES, () -> PkConfig.get().customBackground, v -> PkConfig.get().customBackground = v);

        section("Multiplayer safety");
        toggle("Allow Freelook on multiplayer servers", "Off by default. Some servers may restrict camera mods.",
                () -> PkConfig.get().freelookServers, v -> PkConfig.get().freelookServers = v);

        section("Keys");
        String key = PkClient.menuKey == null ? "" : PkClient.menuKey.getBoundKeyLocalizedText().getString();
        label("Open PK Menu: " + key, PkTheme.text());
        buttonsRow(new PkButton(0, 0, 0, 0, "Change keys", PkButton.Style.SECONDARY, () -> client.setScreen(new KeybindsScreen(this, client.options))));
        section("PK Launcher");
        label(launcherStatus() + ".");
    }

    private void swatches(int[] colors, java.util.function.Supplier<String> get, java.util.function.Consumer<String> set) {
        int size = 14, gap = 6;
        int x = cx;
        PkButton def = new PkButton(0, 0, 0, 0, "Default", get.get().isEmpty() ? PkButton.Style.PRIMARY : PkButton.Style.SECONDARY, () -> {
            set.accept("");
            PkConfig.save();
            clearAndInit();
        });
        int dw = gg.pk.client.ui.PkFont.width(this.textRenderer, "Default") + 16;
        def.setX(x);
        def.setWidth(dw);
        def.setHeight(size + 2);
        placed.add(new Placed(def, cursor));
        x += dw + gap + 2;
        for (int c : colors) {
            if (x + size > cx + cw) { cursor += size + gap; x = cx; }
            String hex = Colors.toHex(c);
            PkSwatch s = new PkSwatch(x, 0, size, c, hex, () -> hex.equalsIgnoreCase(get.get()), () -> {
                set.accept(hex);
                PkConfig.save();
                clearAndInit();
            });
            placed.add(new Placed(s, cursor + 1));
            x += size + gap;
        }
        cursor += size + gap + 2;
    }

    private void buildSearch() {
        heading("Search", "Results for \u201c" + query.trim() + "\u201d");
        int found = 0;
        for (Page p : Page.values()) {
            if (Search.matches(query, p.title, p.about)) {
                widget(new PkButton(0, 0, 0, 0, p.title, PkButton.Style.GHOST, () -> openPage(p)).icon(p.icon).subtitle("Page \u00b7 " + p.about), 26);
                found++;
            }
        }
        for (Entry e : SETTINGS_INDEX) {
            if (Search.matches(query, e.label, e.words)) {
                widget(new PkButton(0, 0, 0, 0, e.label, PkButton.Style.GHOST, () -> openPage(e.page)).icon(e.page.icon).subtitle("Setting \u00b7 " + e.page.title), 26);
                found++;
            }
        }
        for (ModContainer mod : userMods()) {
            if (Search.matches(query, mod.getMetadata().getName(), mod.getMetadata().getDescription())) {
                widget(new PkButton(0, 0, 0, 0, mod.getMetadata().getName(), PkButton.Style.GHOST, () -> openPage(Page.MODS)).icon(Icons.MODS).subtitle("Mod"), 26);
                found++;
                if (found > 40) break;
            }
        }
        if (found == 0) label("Nothing found. Try another word.");
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        int step = (int) Math.round(-vertical * 20);
        if (mouseX >= wx && mouseX < wx + railW + 4 && mouseY >= wy + headerH) {
            railScroll += step;
            clearAndInit();
            return true;
        }
        if (mouseX >= cx && mouseX < cx + cw && mouseY >= cy && mouseY < cy + ch) {
            int before = contentScroll;
            contentScroll += step;
            clearAndInit();
            return contentScroll != before || true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean typing = (search != null && search.isFocused()) || (discoverField != null && discoverField.isFocused());
        if (!typing && PkClient.menuKey != null && PkClient.menuKey.matchesKey(keyCode, scanCode)) {
            close();
            return true;
        }
        if (discoverField != null && discoverField.isFocused() && keyCode == GLFW.GLFW_KEY_ENTER && discoverKind != null) {
            discoverTypedAt = 0;
            if (discoverPending == null) discoverPending = discoverField.getText();
            return true;
        }
        if (search != null && search.isFocused() && keyCode == GLFW.GLFW_KEY_ESCAPE && !query.isEmpty()) {
            search.setText("");
            return true;
        }
        if (!typing && (keyCode == GLFW.GLFW_KEY_PAGE_DOWN || keyCode == GLFW.GLFW_KEY_PAGE_UP)) {
            contentScroll += keyCode == GLFW.GLFW_KEY_PAGE_DOWN ? ch - 20 : -(ch - 20);
            clearAndInit();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean r = super.mouseClicked(mouseX, mouseY, button);
        searchFocused = search != null && search.isFocused();
        discoverFocused = discoverField != null && discoverField.isFocused();
        return r;
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    private int bridgeSeen = -1;

    @Override
    public void tick() {
        // Redraw Skins / Accounts / Home when PK Launcher sends new data or answers a request.
        int rev = PkClient.bridgeRevision();
        if (bridgeSeen == -1) bridgeSeen = rev;
        else if (rev != bridgeSeen) {
            bridgeSeen = rev;
            if (query.isBlank() && (page == Page.SKINS || page == Page.ACCOUNTS || page == Page.HOME || page == Page.FRIENDS)) clearAndInit();
        }
        // Discover: search a moment after typing stops; refresh buttons as installs move along
        if (discoverPending != null && System.currentTimeMillis() - discoverTypedAt > 350 && discoverKind != null) {
            String q = discoverPending;
            discoverPending = null;
            Discover.search(discoverKind).run(q, PkClient.mcVersion(), () -> client.execute(() -> { if (client.currentScreen == this) clearAndInit(); }));
            clearAndInit();
        }
        for (Runnable r : discoverRefresh) r.run();
        String snap = discoverSnapshot();
        if (!snap.equals(discoverSnapshot)) { discoverSnapshot = snap; clearAndInit(); }
        // keep install progress moving on screen and pick up the result when a background install ends
        if ((irisInstall != null && irisInstall.isRunning()) || (voiceInstall != null && voiceInstall.isRunning())) {
            wasRunning = true;
        } else if (wasRunning) {
            wasRunning = false;
            clearAndInit();
        }
    }

    private boolean wasRunning;

    // Discover (Modrinth) state
    private TextFieldWidget discoverField;
    private boolean discoverFocused;
    private String discoverPending;
    private long discoverTypedAt;
    private Discover.Kind discoverKind;
    private final List<Runnable> discoverRefresh = new ArrayList<>();
    private String discoverSnapshot = "";

    // ---------------------------------------------------------------- render

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float p = Ease.progress(openedAt, 200);
        if (client.world == null && ThemeBackground.current() == ThemeBackground.Theme.WORLD) {
            this.renderPanoramaBackground(ctx, delta);
            this.applyBlur();
            ctx.fill(0, 0, this.width, this.height, Colors.withAlpha(PkTheme.background(), 0.55f));
        } else if (client.world == null) ThemeBackground.render(ctx, ThemeBackground.current(), 0, 0, this.width, this.height, ThemeBackground.time());
        else ctx.fill(0, 0, this.width, this.height, Colors.withAlpha(0xFF000000, 0.55f * p));
        ctx.getMatrices().push();
        ctx.getMatrices().translate(0f, (1f - p) * 8f, 0f);
        super.render(ctx, mouseX, mouseY, delta);
        ctx.getMatrices().pop();
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        TextRenderer tr = this.textRenderer;
        // window
        PkDraw.panel(ctx, wx, wy, ww, wh, Colors.withAlpha(PkTheme.background(), 0.94f));
        // header
        PkDraw.rect(ctx, wx + 1, wy + headerH, ww - 2, 1, PkTheme.border());
        PkDraw.mark(ctx, wx + 6, wy + 5, 12);
        if (!iconRail) PkDraw.text(ctx, tr, "PK Menu", wx + 22, wy + 7, PkTheme.text());
        // search box
        int sx = cx, sw = searchWidth();
        PkDraw.coinChip(ctx, tr, wx + ww - 24, wy + 5, PkClient.coinsText(), PkClient.coins() != null);
        PkDraw.panel(ctx, sx, wy + 4, sw, 15, PkTheme.panel());
        PkDraw.icon(ctx, Icons.SEARCH, sx + 4, wy + 7, 9, PkTheme.muted());
        // rail separator
        PkDraw.rect(ctx, wx + railW + 4, wy + headerH + 1, 1, wh - headerH - 2, PkTheme.border());
        // content rows
        ctx.enableScissor(cx - 1, cy, cx + cw + 1, cy + ch);
        for (Row r : rows) {
            int y = cy + r.y - contentScroll;
            if (y + r.h < cy || y > cy + ch) continue;
            r.op.draw(ctx, cx, y, cw);
        }
        ctx.disableScissor();
        // scroll hint
        int contentH = cursor;
        if (contentH > ch) {
            int barH = Math.max(12, ch * ch / contentH);
            int barY = cy + (int) ((ch - barH) * (contentScroll / (double) Math.max(1, contentH - ch)));
            PkDraw.rect(ctx, wx + ww - 4, barY, 2, barH, PkTheme.border());
        }
    }
}
