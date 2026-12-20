package gg.pk.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Player settings for PK Client. Stored as JSON in config/pk-client.json. All access on the client thread. */
public final class PkConfig {
    private static final Logger LOG = LoggerFactory.getLogger("PK Client");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    // Screens
    public boolean classicLoadingScreen = false;
    public boolean classicTitleScreen = false;
    public boolean classicPauseScreen = false;
    // Look and feel
    public boolean reduceMotion = false;
    public boolean syncThemeWithLauncher = true;
    public boolean uiSounds = true;
    /** Moving, blurred Minecraft world behind the lobby and PK Menu (off = solid graphite). */
    public boolean worldBackground = true;
    /** Animated pixel theme behind PK menus (see ThemeBackground.Theme ids). */
    public String menuTheme = "pk-red";
    /** Menus take the accent and background of the pixel theme (custom colours still win). */
    public boolean themeColours = true;
    /** Custom accent as #RRGGBB, or empty to use PK red / the launcher theme. */
    public String customAccent = "";
    /** Custom background as #RRGGBB, or empty for graphite / the launcher theme. */
    public String customBackground = "";
    // Colour filter (world only, HUD stays untouched)
    public String colorFilter = "none";
    /** The filter to bring back when the Colour Filter card is turned on again. */
    public String lastColorFilter = "none";
    public int filterSaturation = 100; // 0..200 %
    public int filterContrast = 100;   // 50..150 %
    public int filterBrightness = 100; // 50..150 %

    // HUD: which live items are on screen
    public boolean hudFps = true;
    public boolean hudCps = false;
    public boolean hudCoords = true;
    public boolean hudPing = true;
    public boolean hudClock = false;
    public boolean hudArmor = true;
    public boolean hudPotions = true;
    public boolean hudKeystrokes = false;
    public boolean hudSpeed = false;
    public boolean hudBackground = true;
    public boolean hudDay = false;
    public boolean keySounds = false;
    public boolean mouseSounds = true;
    public String keySoundPack = "creamy";
    public int keySoundVolume = 60;
    public boolean hudBiome = false;
    public boolean hudMemory = false;
    public boolean hudServer = false;
    public boolean hudCompass = true;
    public boolean hudCombo = false;
    public boolean hudReach = false;
    public boolean hudItems = false;
    /** HUD editor positions: id -> {x fraction, y fraction, own scale}. Missing = default spot. */
    public java.util.Map<String, float[]> hudLayout = new java.util.HashMap<>();
    // Crosshair, hit colour, block outline (see mods/Crosshair)
    public boolean crosshairCustom = false;
    public String crosshairStyle = "cross";
    public int crosshairSize = 5;        // arm length, screen pixels
    public int crosshairGap = 2;
    public int crosshairThickness = 2;
    public int crosshairOpacity = 100;   // %
    public String crosshairColor = "#FFFFFF";
    public boolean crosshairOutline = true;
    public boolean crosshairDot = false;
    public boolean crosshairHighlight = true;
    public String crosshairTargetColor = "#F2333F";
    public boolean blockOutlineCustom = false;
    public String blockOutlineColor = "#F2333F";
    public int blockOutlineOpacity = 80;
    public boolean blockOutlineThick = false;
    public boolean hitColorCustom = false;
    public String hitColor = "#F2333F";
    public int hitOpacity = 50;
    // Mods
    public boolean zoom = true;
    public boolean zoomScroll = true;
    public boolean freelook = true;
    /** Freelook on multiplayer servers: off by default (some servers dislike it), the player may turn it on. */
    public boolean freelookServers = false;
    public boolean fullbright = false;
    // Waypoints
    public boolean screenshotGallery = true;
    public boolean waypoints = true;
    public boolean waypointBeams = true;
    public boolean waypointLabels = true;
    /** Mark where you die, so you can find your things. */
    public boolean deathWaypoint = true;
    /** Remove the death waypoint when you get back to it. */
    public boolean deathClear = true;
    // Chat tweaks
    public boolean chatTimestamps = false;
    public boolean chatHour24 = true;
    public boolean chatStack = true;
    public boolean chatCopy = true;
    public boolean chatMention = true;
    /** HUD size in percent of the GUI scale. */
    public int hudScale = 100;

    // ---- PK Menu v2 (feat/menu-v2)
    /** Module ids pinned to the favourites row of the PK Menu, in order. */
    public java.util.List<String> favourites = new java.util.ArrayList<>(java.util.List.of("fps", "keystrokes", "crosshair", "zoom"));
    /** The first-launch playstyle picker has been answered (or skipped). */
    public boolean firstLaunchDone = false;
    /** Last playstyle preset applied: pvp, survival, builder, performance, or empty. */
    public String playstyle = "";
    /** Last HUD layout preset applied in the HUD editor (pvp, survival, minimal, streamer) or empty. */
    public String hudPreset = "";
    /** HUD editor: snap dragged items to a grid. */
    public boolean hudGrid = true;
    public int hudGridSize = 4;
    /** Party HUD element (members + who is speaking), fed by the launcher bridge. */
    public boolean hudParty = true;
    /** Coordinates box also shows the biome line. */
    public boolean coordsBiome = true;
    /** Crosshair opens up while you move and right after you attack. */
    public boolean crosshairDynamic = false;
    /** Low fire: the first-person fire overlay sits lower. */
    public boolean lowFire = false;
    public int lowFireAmount = 40;   // % pushed down
    /** Clear water: longer view distance under water, no underwater texture overlay. */
    public boolean clearWater = false;
    /** Item physics: dropped items lie flat and stop spinning (look only). */
    public boolean itemPhysics = false;
    /** Auto GG: says your message once when a game you are in ends (servers only, rate limited). */
    public boolean autoGG = false;
    public String autoGGText = "gg";

    // ---- Client polish round (2026-12-05). Every item is a look or a readout; nothing plays the game for you.
    /** Motion blur: blends the last frames into the world image (world only, HUD stays sharp). Off by default. */
    public boolean motionBlur = false;
    public int motionBlurStrength = 40;   // 10..90 %
    /** Zoom: how far the zoom key zooms in (x2..x10), smooth easing, cinematic camera and calmer mouse while zoomed. */
    public int zoomLevel = 4;
    public boolean zoomSmooth = true;
    public boolean zoomCinematic = false;
    public boolean zoomSensitivity = true;
    /** Particle limit: particles further than this from the camera are not spawned (saves frames in big fights). */
    public boolean particleLimit = false;
    public int particleDistance = 24;     // 4..64 blocks
    /** Totem pop counter: counts totems other players (and you) pop, on nametags, in chat and in a HUD box. */
    public boolean totemPops = false;
    public boolean totemPopNametags = true;
    public boolean totemPopChat = true;
    public boolean hudTotemPops = false;
    /** Totem count HUD box (totem icon + how many you carry). */
    public boolean hudTotems = false;
    /** Low totem warning: a red banner (and a sound) when your totems drop to this many or fewer. */
    public boolean lowTotemWarning = false;
    public int lowTotemAt = 1;            // 0..5
    public boolean lowTotemSound = true;
    /** Smooth inventory: container screens pop in and shrink away (off with Reduce motion). */
    public boolean inventoryAnim = true;
    /** Inventory tint: a colour wash over the inventory panel. Colour empty = the accent colour. */
    public boolean inventoryTint = false;
    public String inventoryColor = "";
    public int inventoryTintStrength = 25;   // 5..60 %
    /** Light mode for the PK Menu (and the HUD when lightHud). */
    public boolean lightMode = false;
    public boolean lightHud = true;
    /** Last accent preset picked in PK Colours (pk, ocean, emerald, sunset, violet, rose, gold, mono) or empty. */
    public String accentPreset = "";
    /** Reminder after you pop a totem while more are left in your inventory but your offhand is empty. */
    public boolean offhandReminder = true;

    // ---- Client v3 (2026-12-06). Looks, readouts and comfort only; nothing plays the game for you.
    /** PK menu blur: own Kawase blur behind PK menus (0 = off, 1..20). Replaces the vanilla box blur in every menu
     *  when {@link #betterMenuBlur} is on (vanilla's Menu Background Blurriness slider still sets the strength there). */
    public int menuBlur = 8;
    public boolean betterMenuBlur = true;
    /** Motion blur pauses while a menu is open (chat excluded) and restarts clean when you go back to the game. */
    public boolean motionBlurInMenus = false;
    /** Motion blur also smears your first-person hand and held item (off: the hand stays sharp). */
    public boolean motionBlurHand = false;
    /** ReplayMod: draw the PK HUD over replays too (off: the replay stays clean). */
    public boolean replayShowHud = false;
    /** HUD look: "premium" (soft dark cards, hairline border, indigo accent) or "classic" (PK 0.5 boxes). */
    public String hudStyle = "premium";
    /** HUD accent as #RRGGBB (labels, live dots). Indigo by default; empty = the PK accent colour. */
    public String hudAccent = "#7C83F7";
    /** HUD box opacity in % (premium style). */
    public int hudOpacity = 70;
    /** HUD corner radius in px (premium style). */
    public int hudRadius = 5;
    /** FPS readout also shows the 1% low. */
    public boolean hudFpsLow = false;
    /** Cosmetics: original PK 3D cosmetics (client-side look only). Slot -> cosmetic id ("" = none). */
    public boolean cosmetics = true;
    public java.util.Map<String, String> cosmeticSlots = new java.util.HashMap<>();
    /** Show other PK players' cosmetics (when PK Launcher tells us what they wear). */
    public boolean cosmeticsOthers = true;
    /** Hide head cosmetics while a helmet or head item is worn. */
    public boolean cosmeticsHideWithHelmet = true;
    /** Cosmetic colour as #RRGGBB. */
    public String cosmeticColor = "#7C83F7";
    /** Time changer: client-side time of day (the server's time is untouched). */
    public boolean timeChanger = false;
    public int timeOfDay = 6000;   // 0..23999 ticks
    /** Weather changer: client-side sky. "clear", "rain" or "thunder". */
    public boolean weatherChanger = false;
    public String weather = "clear";
    /** Scoreboard: hide the sidebar, hide the red numbers, scale. */
    public boolean scoreboardTweaks = false;
    public boolean scoreboardHide = false;
    public boolean scoreboardNumbers = false;
    public int scoreboardScale = 100;   // 50..150 %
    /** Boss bars: hide them. */
    public boolean bossBarHide = false;
    /** Low shield: your raised shield sits lower in first person (look only). */
    public boolean lowShield = false;
    public int lowShieldAmount = 30;    // 0..60 %
    /** Own nametag: see your own name in third person. */
    public boolean ownNametag = false;
    /** Longer chat history (vanilla keeps 100 lines). */
    public boolean chatLongHistory = false;
    public int chatHistory = 500;      // 100..1000
    /** FPS Boost: lighter vanilla video settings; the previous values come back when it is turned off. */
    public boolean fpsBoost = false;
    public java.util.Map<String, String> fpsBoostSaved = new java.util.HashMap<>();
    /** Zoom: press once to zoom, press again to stop (instead of holding). */
    public boolean zoomToggle = false;


    // ---- Client v4 (2026-12-06). Looks, readouts and comfort only; nothing plays the game for you.
    /** Custom playstyle presets saved by the player: name -> module ids that are on. */
    public java.util.Map<String, java.util.List<String>> customPresets = new java.util.LinkedHashMap<>();
    /** Last preset applied (built-in id or "custom:<name>"), for the menu tick. */
    public String lastPreset = "";
    /** Content store: open on this tab (mod, resourcepack, shader). */
    public String storeTab = "mod";
    /** Emotes: play on your own player model; send to PK players when the launcher can relay them. */
    public boolean emotes = true;
    public boolean emotesThirdPerson = true;
    public boolean emotesShare = true;
    public boolean emotesOthers = true;
    /** Old (1.7/1.8) first-person animations, look only. */
    public boolean oldAnimations = false;
    public boolean oldSwordBlock = true;
    public boolean oldHideShieldWhenBlocking = true;
    public boolean oldRod = true;
    public boolean oldBow = true;
    public boolean oldEat = true;
    public boolean oldSwingWhileUsing = true;
    public boolean oldArmorFlash = true;
    /** Saturation + hunger overlay on the food bar; durability numbers on the hotbar. */
    public boolean hungerOverlay = false;
    public boolean hungerSaturation = true;
    public boolean hungerPreview = true;
    /** Arrow counter HUD box; only while holding a bow or crossbow when {@link #arrowsOnlyWithBow}. */
    public boolean hudArrows = false;
    public boolean arrowsOnlyWithBow = true;
    /** Pack display: the active resource packs in a HUD box. */
    public boolean hudPacks = false;
    /** Held item info HUD box: name, count in inventory, durability; fades out. */
    public boolean hudHeldItem = false;
    public int heldItemFadeSeconds = 3;   // 1..10, 0 = never fades
    /** Streamer mode: hide your name, the server address and (optionally) coordinates on screen. */
    public boolean streamerMode = false;
    public boolean streamerHideName = true;
    public String streamerAlias = "You";
    public boolean streamerHideServer = true;
    public boolean streamerHideCoords = false;
    /** Tab list: numeric ping, player heads, sort. */
    public boolean tabTweaks = false;
    public boolean tabNumericPing = true;
    public boolean tabHeads = true;
    public String tabSort = "vanilla";    // vanilla, name, ping
    /** Hotbar: slot numbers, durability numbers, vanilla held item name. */
    public boolean hotbarTweaks = false;
    public boolean hotbarNumbers = true;
    public boolean hotbarDurability = true;
    public boolean hotbarHideItemName = false;
    /** Damage: hurt-cam strength (vanilla Damage Tilt option) and crit/sharpness particle multiplier. */
    public boolean damageTweaks = false;
    public int hurtCam = 100;             // 0..100 %
    public int critParticles = 100;       // 0..500 %
    /** Chat search window (Ctrl+F in chat). */
    public boolean chatSearch = true;
    /** Mini-map: OFF by default; surface of loaded chunks only, no entities, no caves. */
    public boolean minimap = false;
    public int minimapSize = 96;          // 64..160 GUI px
    public int minimapZoom = 1;           // 1..4 blocks per pixel
    public boolean minimapRotate = false;
    public boolean minimapCoords = true;
    /** Quick clip: a hotkey asks PK Launcher Studio to save the last N seconds of its replay buffer. */
    public boolean quickClip = true;
    public int clipSeconds = 30;          // 10..120
    // ---- client r3 (feat/client-r3): performance, sharing, safety nets, settings list
    /** Dynamic FPS: lower the frame cap while the game is in the background, minimised or idle. */
    public boolean dynamicFps = true;
    public int unfocusedFps = 30;          // 5..120, another window has focus
    public int minimizedFps = 1;           // 1..30
    public boolean afkFps = true;
    public int afkMinutes = 3;             // 1..15 minutes without input
    public int afkFpsCap = 15;             // 5..60
    public int unfocusedVolume = 50;       // 0..100 % of your volume while unfocused (100 = unchanged)
    /** Entity culling: skip drawing far entities (look only; players are never culled). */
    public boolean entityCull = false;
    public int cullItems = 32;             // 8..128 blocks, 128 = never
    public int cullArmorStands = 48;
    public int cullFrames = 48;            // item frames and paintings
    public int cullMobs = 96;
    public int cullOther = 48;             // xp orbs, arrows and other projectiles
    /** Screenshot share: send a screenshot to PK Launcher (feature screenshot.share). */
    public boolean screenshotShare = true;
    public boolean screenshotAutoShare = false;
    /** Durability alert: banner and sound when a held tool or worn armour piece runs low. */
    public boolean durabilityAlert = true;
    public int durabilityAlertAt = 10;     // 1..50 %
    public boolean durabilityAlertSound = true;
    /** Reconnect button on the disconnect screen, optional auto reconnect. */
    public boolean reconnectButton = true;
    public boolean autoReconnect = false;
    public int autoReconnectSeconds = 5;   // 3..30
    /** Coordinate share hotkey: "chat" puts your position in the chat box (you press Enter), "clipboard" copies it. */
    public boolean coordShare = true;
    public String coordShareMode = "chat";
    public boolean hudSession = false;
    public boolean hudSprint = false;
    /** What Right Shift opens: the tile menu ("tiles") or the compact settings list ("settings"). */
    public String menuOpens = "tiles";
    // Lobby (PK title screen): widgets in display order. Known ids: see LobbyWidgets.
    public java.util.List<String> lobbyWidgets = new java.util.ArrayList<>(java.util.List.of("quickjoin", "news", "clock"));

    private static transient PkConfig instance;
    private static transient Path path;

    public static synchronized PkConfig get() {
        if (instance == null) instance = new PkConfig();
        return instance;
    }

    public static synchronized void load(Path file) {
        path = file;
        PkConfig loaded = null;
        if (Files.isRegularFile(file)) {
            try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                loaded = GSON.fromJson(r, PkConfig.class);
            } catch (IOException | JsonParseException e) {
                LOG.warn("PK Client settings could not be read, using defaults", e);
            }
        }
        instance = loaded == null ? new PkConfig() : loaded;
        instance.sanitize();
    }

    /** Clamp values so a hand-edited file can never break the game. */
    public void sanitize() {
        if (lobbyWidgets == null) lobbyWidgets = new java.util.ArrayList<>(java.util.List.of("quickjoin", "news", "clock"));
        lobbyWidgets = new java.util.ArrayList<>(lobbyWidgets.stream().filter(java.util.Objects::nonNull)
                .filter(LOBBY_WIDGET_IDS::contains).distinct().toList());
        if (colorFilter == null || !ColorFilter.isKnown(colorFilter)) colorFilter = "none";
        if (lastColorFilter == null || !ColorFilter.isKnown(lastColorFilter)) lastColorFilter = "none";
        filterSaturation = clamp(filterSaturation, 0, 200);
        hudScale = clamp(hudScale, 50, 150);
        keySoundVolume = clamp(keySoundVolume, 0, 100);
        if (!"clicky".equals(keySoundPack)) keySoundPack = "creamy";
        java.util.Map<String, float[]> layout = new java.util.HashMap<>();
        if (hudLayout != null) {
            for (var e : hudLayout.entrySet()) {
                float[] v = e.getValue();
                if (e.getKey() == null || v == null || v.length != 3 || gg.pk.client.hud.HudElement.byId(e.getKey()) == null) continue;
                boolean bad = false;
                for (float f : v) if (Float.isNaN(f) || Float.isInfinite(f)) bad = true;
                if (bad) continue;
                layout.put(e.getKey(), new float[]{Math.max(0, Math.min(1, v[0])), Math.max(0, Math.min(1, v[1])), Math.max(0.5f, Math.min(2f, v[2]))});
            }
        }
        hudLayout = layout;
        if (menuTheme == null || menuTheme.isBlank()) menuTheme = "pk-red";
        if (crosshairStyle == null || !gg.pk.client.mods.Crosshair.isStyle(crosshairStyle)) crosshairStyle = "cross";
        crosshairSize = clamp(crosshairSize, 1, 20);
        crosshairGap = clamp(crosshairGap, 0, 12);
        crosshairThickness = clamp(crosshairThickness, 1, 6);
        crosshairOpacity = clamp(crosshairOpacity, 10, 100);
        blockOutlineOpacity = clamp(blockOutlineOpacity, 10, 100);
        hitOpacity = clamp(hitOpacity, 0, 90);
        if (gg.pk.client.util.Colors.parseHex(crosshairColor) == null) crosshairColor = "#FFFFFF";
        if (gg.pk.client.util.Colors.parseHex(crosshairTargetColor) == null) crosshairTargetColor = "#F2333F";
        if (gg.pk.client.util.Colors.parseHex(blockOutlineColor) == null) blockOutlineColor = "#F2333F";
        if (gg.pk.client.util.Colors.parseHex(hitColor) == null) hitColor = "#F2333F";
        filterContrast = clamp(filterContrast, 50, 150);
        filterBrightness = clamp(filterBrightness, 50, 150);
        if (favourites == null) favourites = new java.util.ArrayList<>();
        favourites = new java.util.ArrayList<>(favourites.stream().filter(java.util.Objects::nonNull)
                .filter(f -> f.matches("[a-z0-9_]{1,32}")).distinct().limit(12).toList());
        if (playstyle == null || !PLAYSTYLES.contains(playstyle)) playstyle = "";
        if (hudPreset == null || !HUD_PRESETS.contains(hudPreset)) hudPreset = "";
        hudGridSize = clamp(hudGridSize, 2, 16);
        lowFireAmount = clamp(lowFireAmount, 0, 80);
        motionBlurStrength = clamp(motionBlurStrength, 10, 90);
        zoomLevel = clamp(zoomLevel, 2, 10);
        particleDistance = clamp(particleDistance, 4, 64);
        lowTotemAt = clamp(lowTotemAt, 0, 5);
        inventoryTintStrength = clamp(inventoryTintStrength, 5, 60);
        if (inventoryColor == null || (!inventoryColor.isEmpty() && gg.pk.client.util.Colors.parseHex(inventoryColor) == null)) inventoryColor = "";
        if (accentPreset == null) accentPreset = "";
        if (autoGGText == null || autoGGText.isBlank()) autoGGText = "gg";
        autoGGText = autoGGText.replaceAll("[\\p{Cntrl}]", "").trim();
        if (autoGGText.length() > 32) autoGGText = autoGGText.substring(0, 32);
        if (autoGGText.isEmpty() || autoGGText.startsWith("/")) autoGGText = "gg";   // never a command
        if (customAccent == null || (!customAccent.isEmpty() && gg.pk.client.util.Colors.parseHex(customAccent) == null)) customAccent = "";
        if (customBackground == null || (!customBackground.isEmpty() && gg.pk.client.util.Colors.parseHex(customBackground) == null)) customBackground = "";
        // v3
        menuBlur = clamp(menuBlur, 0, 20);
        if (!"classic".equals(hudStyle)) hudStyle = "premium";
        if (hudAccent == null || (!hudAccent.isEmpty() && gg.pk.client.util.Colors.parseHex(hudAccent) == null)) hudAccent = "#7C83F7";
        hudOpacity = clamp(hudOpacity, 0, 100);
        hudRadius = clamp(hudRadius, 0, 8);
        java.util.Map<String, String> slots = new java.util.HashMap<>();
        if (cosmeticSlots != null) for (var e : cosmeticSlots.entrySet()) {
            if (e.getKey() == null || e.getValue() == null) continue;
            if (gg.pk.client.cosmetics.Cosmetics.validEquip(e.getKey(), e.getValue())) slots.put(e.getKey(), e.getValue());
        }
        cosmeticSlots = slots;
        if (cosmeticColor == null || gg.pk.client.util.Colors.parseHex(cosmeticColor) == null) cosmeticColor = "#7C83F7";
        timeOfDay = clamp(timeOfDay, 0, 23999);
        if (!"rain".equals(weather) && !"thunder".equals(weather)) weather = "clear";
        scoreboardScale = clamp(scoreboardScale, 50, 150);
        lowShieldAmount = clamp(lowShieldAmount, 0, 60);
        chatHistory = clamp(chatHistory, 100, 1000);
        if (fpsBoostSaved == null) fpsBoostSaved = new java.util.HashMap<>();
        // v4
        java.util.Map<String, java.util.List<String>> presets = new java.util.LinkedHashMap<>();
        if (customPresets != null) for (var e : customPresets.entrySet()) {
            String n = gg.pk.client.presets.Presets.cleanName(e.getKey());
            if (n == null || e.getValue() == null || presets.size() >= gg.pk.client.presets.Presets.MAX_CUSTOM) continue;
            presets.put(n, new java.util.ArrayList<>(e.getValue().stream().filter(java.util.Objects::nonNull)
                    .filter(id -> id.matches("[a-z0-9_]{1,40}")).distinct().limit(200).toList()));
        }
        customPresets = presets;
        if (lastPreset == null) lastPreset = "";
        if (!"resourcepack".equals(storeTab) && !"shader".equals(storeTab)) storeTab = "mod";
        heldItemFadeSeconds = clamp(heldItemFadeSeconds, 0, 10);
        streamerAlias = gg.pk.client.streamer.Streamer.cleanAlias(streamerAlias);
        if (!"name".equals(tabSort) && !"ping".equals(tabSort)) tabSort = "vanilla";
        hurtCam = clamp(hurtCam, 0, 100);
        critParticles = clamp(critParticles, 0, 500);
        minimapSize = clamp(minimapSize, 64, 160);
        minimapZoom = clamp(minimapZoom, 1, 4);
        clipSeconds = clamp(clipSeconds, 10, 120);
        // client r3
        unfocusedFps = clamp(unfocusedFps, 5, 120);
        minimizedFps = clamp(minimizedFps, 1, 30);
        afkMinutes = clamp(afkMinutes, 1, 15);
        afkFpsCap = clamp(afkFpsCap, 5, 60);
        unfocusedVolume = clamp(unfocusedVolume, 0, 100);
        cullItems = clamp(cullItems, 8, 128);
        cullArmorStands = clamp(cullArmorStands, 8, 128);
        cullFrames = clamp(cullFrames, 8, 128);
        cullMobs = clamp(cullMobs, 8, 128);
        cullOther = clamp(cullOther, 8, 128);
        durabilityAlertAt = clamp(durabilityAlertAt, 1, 50);
        autoReconnectSeconds = clamp(autoReconnectSeconds, 3, 30);
        if (!"clipboard".equals(coordShareMode)) coordShareMode = "chat";
        if (!"settings".equals(menuOpens)) menuOpens = "tiles";
    }

    public static synchronized void save() {
        saveDueAt = 0;
        if (path == null) return;
        PkConfig c = get();
        c.sanitize();
        try {
            Files.createDirectories(path.getParent());
            Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
            String json = GSON.toJson(c);
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                w.write(json);
            }
            try {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
            }
            // tell the launcher bridge (settings sync, protocol 2); a no-op until the bridge installs a hook
            gg.pk.client.link.PkLink.settingsChanged(json);
        } catch (IOException e) {
            LOG.warn("PK Client settings could not be saved", e);
        }
    }

    private static transient long saveDueAt;

    /** Save a moment later (slider drags, rapid clicks): many changes become one write. */
    public static synchronized void saveSoon() { saveDueAt = System.currentTimeMillis() + 400; }

    /** Writes a pending {@link #saveSoon()} once it is due (called every client tick), or now when {@code force}. */
    public static synchronized void flush(boolean force) {
        if (saveDueAt == 0 || (!force && System.currentTimeMillis() < saveDueAt)) return;
        saveDueAt = 0;
        save();
    }

    /** Serialises the current settings (what save() writes). */
    public static synchronized String toJson() { return GSON.toJson(get()); }

    public static final java.util.Set<String> PLAYSTYLES = java.util.Set.of("pvp", "survival", "builder", "performance");
    public static final java.util.Set<String> HUD_PRESETS = java.util.Set.of("pvp", "survival", "minimal", "streamer");

    /** Every lobby widget id the game knows. Unknown ids in the file are dropped. */
    public static final java.util.Set<String> LOBBY_WIDGET_IDS =
            java.util.Set.of("quickjoin", "news", "clock", "stats", "tip", "friends");

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
}
