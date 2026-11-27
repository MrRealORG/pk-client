package gg.pk.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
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
    private static final int SERVER_SAFETY_VERSION = 1;

    // Screens
    public boolean classicLoadingScreen = false;
    public boolean classicTitleScreen = false;
    public boolean classicPauseScreen = false;
    // Look and feel
    public boolean reduceMotion = false;
    public boolean syncThemeWithLauncher = true;
    public boolean uiSounds = true;
    /** Custom accent as #RRGGBB, or empty to use PK red / the launcher theme. */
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
    public boolean hudParty = true;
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
    /** Explicit opt-in for Freelook on multiplayer servers; migrated legacy defaults are reset to false. */
    public boolean freelookServers = false;
    /** Bumped when a safety default needs a one-time migration of old settings. */
    public int serverSafetyVersion = 1;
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
        boolean migrateServerSafety = false;
        if (Files.isRegularFile(file)) {
            try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                JsonObject raw = GSON.fromJson(r, JsonObject.class);
                if (raw != null) {
                    migrateServerSafety = storedServerSafetyVersion(raw) < SERVER_SAFETY_VERSION;
                    loaded = GSON.fromJson(raw, PkConfig.class);
                }
            } catch (IOException | JsonParseException e) {
                LOG.warn("PK Client settings could not be read, using defaults", e);
            }
        }
        instance = loaded == null ? new PkConfig() : loaded;
        if (migrateServerSafety) {
            // Before the policy migration, the serialized default allowed Freelook on every server.
            // There was no UI for an explicit opt-in, so old true values were the unsafe default.
            instance.freelookServers = false;
            instance.serverSafetyVersion = SERVER_SAFETY_VERSION;
        }
        instance.sanitize();
        if (migrateServerSafety) save();
    }

    private static int storedServerSafetyVersion(JsonObject raw) {
        JsonElement value = raw.get("serverSafetyVersion");
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) return 0;
        try { return value.getAsInt(); } catch (NumberFormatException | UnsupportedOperationException e) { return 0; }
    }

    /** Clamp values so a hand-edited file can never break the game. */
    public void sanitize() {
        if (serverSafetyVersion < SERVER_SAFETY_VERSION) serverSafetyVersion = SERVER_SAFETY_VERSION;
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
        if (customAccent == null || (!customAccent.isEmpty() && gg.pk.client.util.Colors.parseHex(customAccent) == null)) customAccent = "";
        if (customBackground == null || (!customBackground.isEmpty() && gg.pk.client.util.Colors.parseHex(customBackground) == null)) customBackground = "";
    }

    public static synchronized void save() {
        if (path == null) return;
        PkConfig c = get();
        c.sanitize();
        try {
            Files.createDirectories(path.getParent());
            Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(c, w);
            }
            try {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            LOG.warn("PK Client settings could not be saved", e);
        }
    }

    /** Every lobby widget id the game knows. Unknown ids in the file are dropped. */
    public static final java.util.Set<String> LOBBY_WIDGET_IDS =
            java.util.Set.of("quickjoin", "news", "clock", "stats", "tip", "friends");

    private static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
}
