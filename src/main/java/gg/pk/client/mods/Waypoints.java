package gg.pk.client.mods;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Waypoints: places you mark, shown as a beam in the world and a label on screen. Saved per world (or server)
 * in config/pk-client-waypoints.json. Pure data and rules live here; drawing is in {@link WaypointRender}.
 */
public final class Waypoints {
    private static final Logger LOG = LoggerFactory.getLogger("PK Client");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type TYPE = new TypeToken<LinkedHashMap<String, ArrayList<Waypoint>>>() {}.getType();

    /** Beam and marker colours, RGB. */
    public static final int[] COLORS = {0xF2333F, 0xF59E0B, 0xFACC15, 0x4ADE80, 0x2DD4BF, 0x38BDF8, 0x818CF8, 0xC084FC, 0xF472B6, 0xFFFFFF};
    public static final int MAX_PER_WORLD = 100;
    public static final String DEATH_NAME = "Last death";

    /** One saved place. Coordinates are block positions. */
    public static final class Waypoint {
        public String name = "Waypoint";
        public int x, y, z;
        public String dim = "minecraft:overworld";
        public int color = COLORS[0];
        public boolean visible = true;
        public boolean death;

        public Waypoint() {}

        public Waypoint(String name, int x, int y, int z, String dim, int color, boolean death) {
            this.name = name; this.x = x; this.y = y; this.z = z; this.dim = dim; this.color = color & 0xFFFFFF; this.death = death;
        }

        public double distanceTo(double px, double py, double pz) {
            double dx = x + 0.5 - px, dy = y + 0.5 - py, dz = z + 0.5 - pz;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
    }

    private static Map<String, ArrayList<Waypoint>> store = new LinkedHashMap<>();
    private static Path file;

    private Waypoints() {}

    // ------------------------------------------------------------ pure rules (unit tested)

    /** "42 m", "1.3 km". Never negative. */
    public static String distanceText(double blocks) {
        double d = Math.max(0, blocks);
        if (d < 1000) return Math.round(d) + " m";
        return String.format(Locale.ROOT, "%.1f km", d / 1000.0);
    }

    /** Short dimension name for the list: Overworld, Nether, End, or the id after the colon. */
    public static String dimName(String dim) {
        if (dim == null) return "Overworld";
        return switch (dim) {
            case "minecraft:overworld" -> "Overworld";
            case "minecraft:the_nether" -> "Nether";
            case "minecraft:the_end" -> "End";
            default -> dim.contains(":") ? dim.substring(dim.indexOf(':') + 1) : dim;
        };
    }

    /** Cleans a typed name: trimmed, 24 characters at most, never empty. */
    public static String cleanName(String s) {
        String t = s == null ? "" : s.strip().replaceAll("\\s+", " ");
        if (t.length() > 24) t = t.substring(0, 24).stripTrailing();
        return t.isEmpty() ? "Waypoint" : t;
    }

    /** The first "Waypoint N" name that isn't taken. */
    public static String nextName(List<Waypoint> list) {
        for (int i = 1; i < 1000; i++) {
            String n = "Waypoint " + i;
            boolean used = false;
            for (Waypoint w : list) if (w.name.equalsIgnoreCase(n)) { used = true; break; }
            if (!used) return n;
        }
        return "Waypoint";
    }

    /** Only one death waypoint is kept per world: the newest replaces the old one. */
    public static void putDeath(List<Waypoint> list, Waypoint death) {
        list.removeIf(w -> w.death);
        death.death = true;
        death.name = DEATH_NAME;
        list.add(0, death);
    }

    /** True when you are close enough to the waypoint to count as having got back to it. */
    public static boolean reached(Waypoint w, double px, double py, double pz, double within) {
        return w.distanceTo(px, py, pz) <= within;
    }

    /**
     * Where a point lands on screen. {@code clip} is the point after the view and projection matrices
     * (x, y, z, w). Returns {screenX, screenY} in GUI pixels, or null when the point is behind you.
     */
    public static float[] toScreen(float cx, float cy, float cz, float cw, int guiW, int guiH) {
        if (cw <= 0.001f) return null;
        float nx = cx / cw, ny = cy / cw;
        return new float[]{(nx * 0.5f + 0.5f) * guiW, (0.5f - ny * 0.5f) * guiH};
    }

    // ------------------------------------------------------------ storage

    public static synchronized void load(Path f) {
        file = f;
        store = new LinkedHashMap<>();
        if (!Files.isRegularFile(f)) return;
        try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
            Map<String, ArrayList<Waypoint>> m = GSON.fromJson(r, TYPE);
            if (m != null) for (var e : m.entrySet()) {
                if (e.getKey() == null || e.getValue() == null) continue;
                ArrayList<Waypoint> clean = new ArrayList<>();
                for (Waypoint w : e.getValue()) {
                    if (w == null) continue;
                    w.name = cleanName(w.name);
                    if (w.dim == null || w.dim.isBlank()) w.dim = "minecraft:overworld";
                    w.color &= 0xFFFFFF;
                    clean.add(w);
                    if (clean.size() >= MAX_PER_WORLD + 1) break;
                }
                store.put(e.getKey(), clean);
            }
        } catch (IOException | JsonParseException e) {
            LOG.warn("PK waypoints could not be read, starting empty", e);
        }
    }

    public static synchronized void save() {
        if (file == null) return;
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) { GSON.toJson(store, TYPE, w); }
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOG.warn("PK waypoints could not be saved", e);
        }
    }

    /** The mutable list for one world key (created when missing). */
    public static synchronized List<Waypoint> of(String worldKey) {
        return store.computeIfAbsent(worldKey, k -> new ArrayList<>());
    }

    /** Test hook: drop everything. */
    public static synchronized void reset() { store = new LinkedHashMap<>(); file = null; }

    public static synchronized String toJson() { return GSON.toJson(store, TYPE); }

    public static synchronized void fromJson(String json) {
        store = GSON.fromJson(json, TYPE);
    }
}
