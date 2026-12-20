package gg.pk.client.presets;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Playstyle presets: one click switches a whole set of PK modules on or off. Five built-in presets (PvP, Survival,
 * Building, Minimal, Recording) plus up to {@link #MAX_CUSTOM} presets the player saves from what is on right now.
 * Pure Java (no Minecraft classes) so it is unit-tested and portable; the menu applies the plan through the module
 * registry. A preset never touches cosmetics, vanilla options (toggle sprint/sneak), colours, chat-sending modules
 * (Auto GG) or the mini-map (that one stays a deliberate choice of the player).
 */
public final class Presets {
    private Presets() {}

    public static final int MAX_CUSTOM = 12;
    public static final String CUSTOM_PREFIX = "custom:";

    public record Preset(String id, String name, String about, String icon, Set<String> on) {}

    public static final Preset PVP = new Preset("pvp", "PvP", "Keystrokes, CPS, combo, crosshair, old animations", "reach",
            Set.of("fps", "cps", "keystrokes", "armor", "potions", "ping", "crosshair", "hitcolor", "reach", "combo", "totems",
                    "lowtotem", "totempops", "lowfire", "lowshield", "oldanim", "damage", "tablist", "hotbar", "arrows",
                    "particles", "zoom", "freelook", "chat", "chathistory", "chatsearch", "emotes", "durability", "sprintstatus"));
    public static final Preset SURVIVAL = new Preset("survival", "Survival", "Coordinates, waypoints, hunger, durability", "waypoints",
            Set.of("fps", "coords", "compass", "armor", "potions", "clock", "day", "biome", "waypoints", "deathpoint",
                    "itemphysics", "hunger", "arrows", "helditem", "hotbar", "zoom", "freelook", "chat", "chathistory",
                    "chatsearch", "tablist", "emotes", "screenshots", "durability", "session"));
    public static final Preset BUILDING = new Preset("building", "Building", "Coordinates, fullbright, zoom, clear sky", "outline",
            Set.of("fps", "coords", "compass", "biome", "fullbright", "zoom", "freelook", "outline", "clearwater", "waypoints",
                    "timechanger", "weatherchanger", "helditem", "hotbar", "chat", "chatsearch", "screenshots", "packs", "durability"));
    public static final Preset MINIMAL = new Preset("minimal", "Minimal", "Just FPS, zoom and chat", "fps",
            Set.of("fps", "zoom", "chat", "chatsearch", "screenshots"));
    public static final Preset RECORDING = new Preset("recording", "Recording", "Streamer mode, keystrokes, clean screen", "screenshots",
            Set.of("keystrokes", "cps", "crosshair", "streamer", "packs", "ownnametag", "zoom", "freelook", "chat",
                    "chatsearch", "emotes", "screenshots"));
    public static final List<Preset> BUILT_IN = List.of(PVP, SURVIVAL, BUILDING, MINIMAL, RECORDING);

    /** Modules a preset never switches. */
    public static final Set<String> NEVER = Set.of("togglesprint", "togglesneak", "colours", "hudstyle", "menublur",
            "pkskins", "presets", "store", "clip", "party", "filter", "autogg", "minimap", "cosmetics", "themes", "fpsboost",
            "inventory", "keysounds",
            // client r3: performance and safety switches are the player's own choice, never flipped by a preset
            "dynamicfps", "entitycull", "reconnect", "screenshotshare", "coordshare", "menustyle");

    public static Preset builtIn(String id) {
        for (Preset p : BUILT_IN) if (p.id().equals(id)) return p;
        return null;
    }

    /** True when a preset may switch this module ({@code cosmetic} = module is in the Cosmetics category). */
    public static boolean managed(String moduleId, boolean cosmetic) {
        return moduleId != null && !cosmetic && !NEVER.contains(moduleId) && !moduleId.startsWith("cos_");
    }

    /** Privacy switches a preset may turn on (Recording) but never off: streamer mode stays on once you chose it. */
    public static final Set<String> ONLY_ON = Set.of("streamer");

    /** What applying a preset does: every managed module id -> on/off. Unknown ids in {@code on} are ignored. */
    public static Map<String, Boolean> plan(Collection<String> on, Collection<String> managedIds) {
        Map<String, Boolean> out = new LinkedHashMap<>();
        for (String id : managedIds) {
            boolean v = on.contains(id);
            if (!v && ONLY_ON.contains(id)) continue;
            out.put(id, v);
        }
        return out;
    }

    /** The managed module ids that are on right now (what "Save as preset" stores). */
    public static List<String> capture(Map<String, Boolean> state) {
        List<String> out = new ArrayList<>();
        for (var e : state.entrySet()) if (Boolean.TRUE.equals(e.getValue())) out.add(e.getKey());
        return out;
    }

    /** How many modules a plan would change compared to now. */
    public static int changes(Map<String, Boolean> plan, Map<String, Boolean> now) {
        int n = 0;
        for (var e : plan.entrySet()) if (!e.getValue().equals(now.getOrDefault(e.getKey(), Boolean.FALSE))) n++;
        return n;
    }

    /** Preset names: printable, 1..24 chars, trimmed; null when nothing is left. */
    public static String cleanName(String name) {
        if (name == null) return null;
        String s = name.replaceAll("\u00a7.?", "").replaceAll("[\\p{Cntrl}]", "").trim().replaceAll("\\s+", " ");
        if (s.length() > 24) s = s.substring(0, 24).trim();
        return s.isEmpty() ? null : s;
    }

    /** The next free "My preset N" name. */
    public static String nextName(Collection<String> taken) {
        for (int i = 1; i < 1000; i++) {
            String n = "My preset " + i;
            if (!taken.contains(n)) return n;
        }
        return "My preset";
    }
}
