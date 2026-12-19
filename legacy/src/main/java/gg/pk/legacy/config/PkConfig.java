package gg.pk.legacy.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Everything PK Client 1.8.9 remembers, saved as config/pk-client-legacy.json. Plain fields so the old Gson in 1.8.9
 * can read and write it; unknown or missing fields fall back to the defaults below. Save is atomic (temp + rename).
 */
public final class PkConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static PkConfig instance = new PkConfig();
    private static File file;

    // ---- HUD widgets (ids match the 1.21 client and docs/BRIDGE.md client.settings "hud")
    public Map<String, Widget> hud = new LinkedHashMap<String, Widget>();
    public String hudStyle = "premium";      // premium | classic
    public int hudOpacity = 70;              // card background %
    public boolean hudShadow = false;

    // ---- core modules
    public boolean zoom = true;
    public int zoomFactor = 4;               // 2..10
    public boolean zoomSmooth = true;
    public boolean zoomScroll = true;
    public boolean zoomSmoothCamera = false;
    public boolean fullbright = false;
    public boolean toggleSprint = false;
    public boolean toggleSneak = false;
    public boolean freelook = true;
    public boolean freelookServers = false;  // server-safe: off on servers unless the player allows it
    public boolean freelookThirdPerson = true;

    // ---- visuals
    public boolean crosshair = false;
    public Crosshair crosshairStyle = new Crosshair();
    public boolean blockOutline = false;
    public String outlineColor = "#7C83F7";
    public int outlineWidth = 2;             // 1..5 px
    public int outlineAlpha = 80;            // %
    public boolean hitColor = false;
    public String hitColorValue = "#7C83F7";
    public int hitColorAlpha = 30;           // %
    public boolean lowFire = false;
    public int lowFireAmount = 30;           // % lower
    public boolean scoreboard = true;
    public boolean scoreboardHide = false;
    public boolean scoreboardNumbers = true; // false = hide the red numbers
    public int scoreboardScale = 100;        // 50..150 %
    public boolean menuBlur = true;
    public int menuBlurStrength = 8;         // 1..20
    public boolean menuBlurEverywhere = false;
    public boolean motionBlur = false;       // off by default
    public int motionBlurStrength = 40;      // 10..90 %
    public boolean fpsBoost = false;
    public boolean fpsBoostClouds = true;
    public boolean fpsBoostShadows = true;
    public boolean fpsBoostParticles = true;
    public boolean fpsBoostFastGraphics = false;

    // ---- chat / social
    public boolean chatTweaks = true;
    public boolean chatTimestamps = false;
    public boolean chatStack = true;         // "message (x3)" instead of repeats
    public boolean chatNoBackground = false;
    public boolean autoGG = false;
    public String autoGGText = "gg";

    // ---- waypoints
    public boolean waypoints = true;
    public boolean deathWaypoint = true;
    public boolean waypointBeams = true;
    public List<Waypoint> waypointList = new ArrayList<Waypoint>();

    // ---- cosmetics v2 (shared catalogue; no capes)
    public Map<String, String> cosmetics = new LinkedHashMap<String, String>();   // slot -> id
    public String cosmeticColor = "";                                             // "" = each item's own colours
    public Map<String, String> cosmeticColors = new LinkedHashMap<String, String>(); // slot -> #RRGGBB
    public List<String> cosmeticOwned = new ArrayList<String>();                  // priced items unlocked in PK Launcher
    public boolean cosmeticsReduced = false;                                      // no particles
    public boolean cosmeticsV2 = false;
    public boolean cosmeticsHideWithHelmet = true;
    public boolean cosmeticsShowOthers = true;

    // ---- PK look
    public String accent = "#7C83F7";        // PK Colours: indigo default
    public boolean followLauncherTheme = true;
    public boolean reduceMotion = false;
    public boolean pkMenuButton = true;
    public List<String> favourites = new ArrayList<String>();

    public static final class Widget {
        public boolean enabled;
        public float x, y;        // fractions of the screen (0..1), like client.settings
        public float scale = 1f;
        public Widget() {}
        public Widget(boolean enabled, float x, float y) { this.enabled = enabled; this.x = x; this.y = y; }
    }

    public static final class Crosshair {
        public String shape = "cross";   // cross | dot | circle | square | t
        public int size = 5;             // arm length px
        public int gap = 2;
        public int thickness = 1;
        public boolean outline = true;
        public boolean centerDot = false;
        public String color = "#FFFFFF";
        public int alpha = 100;
    }

    public static final class Waypoint {
        public String name;
        public int x, y, z;
        public int dimension;            // -1 nether, 0 overworld, 1 end
        public String world;             // server address or "singleplayer:<save>"
        public String color = "#7C83F7";
        public boolean visible = true;
        public boolean death;
        public Waypoint() {}
        public Waypoint(String name, int x, int y, int z, int dimension, String world, boolean death) {
            this.name = name; this.x = x; this.y = y; this.z = z; this.dimension = dimension; this.world = world; this.death = death;
        }
    }

    public static PkConfig get() { return instance; }

    /** Default HUD layout: a tidy column top-left, keystrokes bottom-left, armor bottom-right. */
    public void fillDefaults() {
        putDefault("fps", true, 0.01f, 0.01f);
        putDefault("cps", true, 0.01f, 0.06f);
        putDefault("ping", true, 0.01f, 0.11f);
        putDefault("coords", false, 0.01f, 0.16f);
        putDefault("compass", false, 0.40f, 0.01f);
        putDefault("clock", false, 0.01f, 0.24f);
        putDefault("combo", false, 0.01f, 0.29f);
        putDefault("reach", false, 0.01f, 0.34f);
        putDefault("speed", false, 0.01f, 0.39f);
        putDefault("server", false, 0.01f, 0.44f);
        putDefault("memory", false, 0.01f, 0.49f);
        putDefault("potions", true, 0.01f, 0.56f);
        putDefault("keystrokes", true, 0.01f, 0.72f);
        putDefault("armor", true, 0.90f, 0.70f);
        putDefault("sprint", true, 0.01f, 0.95f);
        if (crosshairStyle == null) crosshairStyle = new Crosshair();
        if (waypointList == null) waypointList = new ArrayList<Waypoint>();
        if (cosmetics == null) cosmetics = new LinkedHashMap<String, String>();
        if (cosmeticColors == null) cosmeticColors = new LinkedHashMap<String, String>();
        if (cosmeticOwned == null) cosmeticOwned = new ArrayList<String>();
        if (!cosmeticsV2) { if ("#7C83F7".equalsIgnoreCase(cosmeticColor)) cosmeticColor = ""; cosmeticsV2 = true; }
        if (cosmeticColor == null) cosmeticColor = "";
        if (favourites == null) favourites = new ArrayList<String>();
    }

    private void putDefault(String id, boolean on, float x, float y) {
        if (hud == null) hud = new LinkedHashMap<String, Widget>();
        if (!hud.containsKey(id) || hud.get(id) == null) hud.put(id, new Widget(on, x, y));
    }

    public Widget widget(String id) {
        Widget w = hud.get(id);
        if (w == null) { w = new Widget(false, 0.01f, 0.01f); hud.put(id, w); }
        return w;
    }

    public static void load(File configDir) {
        file = new File(configDir, "pk-client-legacy.json");
        PkConfig c = null;
        if (file.isFile()) {
            Reader r = null;
            try {
                r = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8);
                c = GSON.fromJson(r, PkConfig.class);
            } catch (Exception e) {
                c = null; // broken file: keep defaults, it is rewritten on the next save
            } finally {
                if (r != null) try { r.close(); } catch (Exception ignored) { }
            }
        }
        instance = c == null ? new PkConfig() : c;
        instance.fillDefaults();
    }

    public static void save() {
        if (file == null) return;
        File tmp = new File(file.getPath() + ".tmp");
        Writer w = null;
        try {
            file.getParentFile().mkdirs();
            w = new OutputStreamWriter(new FileOutputStream(tmp), StandardCharsets.UTF_8);
            GSON.toJson(instance, w);
            w.close();
            w = null;
            if (file.exists() && !file.delete()) return;
            if (!tmp.renameTo(file)) tmp.delete();
        } catch (Exception ignored) {
        } finally {
            if (w != null) try { w.close(); } catch (Exception ignored) { }
        }
    }

    /** For unit tests. */
    public static String toJson(PkConfig c) { return GSON.toJson(c); }
    public static PkConfig fromJson(String s) { PkConfig c = GSON.fromJson(s, PkConfig.class); c.fillDefaults(); return c; }
}
