package gg.pk.client.hud;

import gg.pk.client.config.PkConfig;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * HUD layout presets for the HUD editor: which items are on, and where the ones that matter sit (fractions of the
 * free space, like saved positions, so they follow their edge on any window size). Items without a spot use the
 * default stack. Applying a preset replaces the current layout; the editor offers Reset to go back to defaults.
 */
public final class HudPresets {
    private HudPresets() {}

    public record Preset(String id, String title, Set<String> on, Map<String, float[]> spots) {}

    private static Map<String, float[]> spots(Object... kv) {
        Map<String, float[]> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], (float[]) kv[i + 1]);
        return m;
    }

    private static float[] at(float fx, float fy, float scale) { return new float[]{fx, fy, scale}; }

    public static final Preset PVP = new Preset("pvp", "PvP",
            Set.of("fps", "cps", "ping", "keystrokes", "armor", "potions", "combo", "reach", "party"),
            spots("keystrokes", at(1f, 1f, 1f), "armor", at(1f, 0.5f, 1f), "potions", at(1f, 0f, 1f), "party", at(0f, 0.55f, 1f)));
    public static final Preset SURVIVAL = new Preset("survival", "Survival",
            Set.of("fps", "coords", "compass", "clock", "day", "armor", "potions", "party"),
            spots("compass", at(0.5f, 0f, 1f), "armor", at(1f, 0.5f, 1f), "potions", at(1f, 0f, 1f), "party", at(0f, 0.6f, 1f)));
    public static final Preset MINIMAL = new Preset("minimal", "Minimal",
            Set.of("fps", "coords"),
            spots("fps", at(0f, 0f, 0.8f)));
    /** Streamer: nothing that gives away where you are or which server (no coordinates, no address, no biome). */
    public static final Preset STREAMER = new Preset("streamer", "Streamer",
            Set.of("fps", "cps", "keystrokes", "armor", "potions", "clock", "party"),
            spots("keystrokes", at(1f, 1f, 1.2f), "clock", at(1f, 0f, 1f), "armor", at(1f, 0.5f, 1f), "party", at(0f, 0.5f, 1f)));

    public static final Preset[] ALL = {PVP, SURVIVAL, MINIMAL, STREAMER};

    public static Preset byId(String id) {
        for (Preset p : ALL) if (p.id().equals(id)) return p;
        return null;
    }

    /** Turns items on/off and places them as the preset says. Does not save; the caller saves. */
    public static void apply(Preset p) {
        PkConfig c = PkConfig.get();
        for (HudElement e : HudElement.values()) e.setEnabled(p.on().contains(e.id));
        c.hudLayout.clear();
        for (var s : p.spots().entrySet()) {
            if (HudElement.byId(s.getKey()) == null) continue;
            float[] v = s.getValue();
            c.hudLayout.put(s.getKey(), new float[]{v[0], v[1], v[2]});
        }
        if (p == STREAMER) { c.hudServer = false; c.hudBiome = false; c.coordsBiome = false; }
        c.hudPreset = p.id();
    }
}
