package gg.pk.client.presets;

import gg.pk.client.config.PkConfig;
import gg.pk.client.menu.ModuleRegistry;
import gg.pk.client.menu.PkModules;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Game side of {@link Presets}: reads and switches the real PK modules. */
public final class PresetApply {
    private PresetApply() {}

    /** Every managed module and whether it is on right now. */
    public static Map<String, Boolean> now() {
        Map<String, Boolean> m = new LinkedHashMap<>();
        for (ModuleRegistry.Module mod : PkModules.registry().all()) {
            if (Presets.managed(mod.id(), mod.category() == ModuleRegistry.Category.COSMETICS)) m.put(mod.id(), mod.on());
        }
        return m;
    }

    /** The module ids a preset key turns on ("pvp" or "custom:Name"), or null when unknown. */
    public static List<String> onSet(String key) {
        if (key == null) return null;
        if (key.startsWith(Presets.CUSTOM_PREFIX)) {
            List<String> l = PkConfig.get().customPresets.get(key.substring(Presets.CUSTOM_PREFIX.length()));
            return l == null ? null : new ArrayList<>(l);
        }
        Presets.Preset p = Presets.builtIn(key);
        return p == null ? null : new ArrayList<>(p.on());
    }

    public static Map<String, Boolean> plan(String key) {
        List<String> on = onSet(key);
        return on == null ? Map.of() : Presets.plan(on, now().keySet());
    }

    /** Applies a preset; returns how many modules changed (-1 when the preset is unknown). */
    public static int apply(String key) {
        List<String> on = onSet(key);
        if (on == null) return -1;
        Map<String, Boolean> before = now();
        Map<String, Boolean> plan = Presets.plan(on, before.keySet());
        int n = Presets.changes(plan, before);
        PkModules.applyBatch(plan);
        PkConfig.get().lastPreset = key;
        PkConfig.save();
        return n;
    }

    /** Saves what is on now under {@code name} (cleaned; a free "My preset N" when blank). Returns the saved name or null when full. */
    public static String saveCurrent(String name) {
        PkConfig c = PkConfig.get();
        String n = Presets.cleanName(name);
        if (n == null) n = Presets.nextName(c.customPresets.keySet());
        if (!c.customPresets.containsKey(n) && c.customPresets.size() >= Presets.MAX_CUSTOM) return null;
        c.customPresets.put(n, Presets.capture(now()));
        c.lastPreset = Presets.CUSTOM_PREFIX + n;
        PkConfig.save();
        return n;
    }

    public static void delete(String name) {
        PkConfig c = PkConfig.get();
        c.customPresets.remove(name);
        if ((Presets.CUSTOM_PREFIX + name).equals(c.lastPreset)) c.lastPreset = "";
        PkConfig.save();
    }

    /** Display name for a preset key. */
    public static String title(String key) {
        if (key == null || key.isEmpty()) return "";
        if (key.startsWith(Presets.CUSTOM_PREFIX)) return key.substring(Presets.CUSTOM_PREFIX.length());
        Presets.Preset p = Presets.builtIn(key);
        return p == null ? key : p.name();
    }
}
