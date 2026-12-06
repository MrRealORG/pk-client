package gg.pk.client.menu;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Every module on the PK Menu tile grid. Pure Java (no Minecraft classes) so the registry is unit-tested; the game
 * fills it in {@link PkModules}. A module is a name, an icon, an on/off switch and a short list of settings that the
 * generic settings panel draws. Modules with a big editor of their own (crosshair, waypoints, HUD) set {@code editor}.
 */
public final class ModuleRegistry {
    public enum Category {
        ALL("All", "grid"), HUD("HUD", "hud"), COMBAT("Combat", "reach"), VISUAL("Visual", "freelook"),
        WORLD("World", "world"), UTILITY("Utility", "gear"), SOCIAL("Social", "party"),
        COSMETICS("Cosmetics", "star");
        public final String title, icon;
        Category(String title, String icon) { this.title = title; this.icon = icon; }
    }

    /** One setting the generic panel can draw. */
    public sealed interface Setting permits Toggle, Slider, Choice {
        String label();
    }

    public record Toggle(String label, BooleanSupplier get, Consumer<Boolean> set) implements Setting {}

    public record Slider(String label, int min, int max, int step, String unit, IntSupplier get, IntConsumer set) implements Setting {
        public int clamp(int v) { return Math.max(min, Math.min(max, v)); }
    }

    public record Choice(String label, List<String> ids, List<String> labels, java.util.function.Supplier<String> get,
                         Consumer<String> set) implements Setting {
        public String next() {
            int i = ids.indexOf(get.get());
            return ids.get((i + 1) % ids.size());
        }
        public String currentLabel() {
            int i = ids.indexOf(get.get());
            return i < 0 ? labels.get(0) : labels.get(i);
        }
    }

    /**
     * @param keywords extra search words
     * @param serverNote non-null when the module behaves differently on servers (shown in the tooltip)
     * @param editor optional action that opens the module's own editor screen (null = generic panel only)
     */
    public record Module(String id, String name, String about, Category category, String icon, String keywords,
                         BooleanSupplier get, Consumer<Boolean> set, List<Setting> settings, Runnable editor,
                         String serverNote) {
        public boolean on() {
            try { return get.getAsBoolean(); } catch (RuntimeException e) { return false; }
        }
        public void toggle() { set.accept(!on()); }
        public boolean hasSettings() { return !settings.isEmpty() || editor != null; }
    }

    private final Map<String, Module> byId = new LinkedHashMap<>();

    /** Adds a module. Ids are unique, lower-case, [a-z0-9_]. */
    public Module add(Module m) {
        if (m.id() == null || !m.id().matches("[a-z0-9_]+")) throw new IllegalArgumentException("bad module id: " + m.id());
        if (m.category() == Category.ALL) throw new IllegalArgumentException("ALL is a view, not a category: " + m.id());
        if (byId.putIfAbsent(m.id(), m) != null) throw new IllegalArgumentException("duplicate module id: " + m.id());
        return m;
    }

    public Module get(String id) { return byId.get(id); }

    public Collection<Module> all() { return Collections.unmodifiableCollection(byId.values()); }

    public int size() { return byId.size(); }

    /** Modules in a category (ALL = every module), in registration order. */
    public List<Module> in(Category c) {
        List<Module> out = new ArrayList<>();
        for (Module m : byId.values()) if (c == Category.ALL || m.category() == c) out.add(m);
        return out;
    }

    public int count(Category c) {
        if (c == Category.ALL) return byId.size();
        int n = 0;
        for (Module m : byId.values()) if (m.category() == c) n++;
        return n;
    }

    /** Modules matching every word of {@code query} (name, about, keywords, setting labels), within a category. */
    public List<Module> search(Category c, String query) {
        List<Module> base = in(c);
        if (query == null || query.isBlank()) return base;
        String[] words = query.toLowerCase(Locale.ROOT).trim().split("\\s+");
        List<Module> out = new ArrayList<>();
        for (Module m : base) {
            StringBuilder hay = new StringBuilder(m.name()).append(' ').append(m.about()).append(' ').append(m.keywords())
                    .append(' ').append(m.category().title);
            for (Setting s : m.settings()) hay.append(' ').append(s.label());
            String h = hay.toString().toLowerCase(Locale.ROOT);
            boolean all = true;
            for (String w : words) if (!h.contains(w)) { all = false; break; }
            if (all) out.add(m);
        }
        return out;
    }

    /** Favourite modules in the stored order, skipping ids that no longer exist. */
    public List<Module> favourites(List<String> ids) {
        List<Module> out = new ArrayList<>();
        if (ids == null) return out;
        for (String id : ids) {
            Module m = byId.get(id);
            if (m != null && !out.contains(m)) out.add(m);
        }
        return out;
    }

    /** Adds or removes {@code id} from a favourites list (in place). Returns true when it is now a favourite. */
    public static boolean toggleFavourite(List<String> favs, String id) {
        if (favs.remove(id)) return false;
        favs.add(id);
        return true;
    }

    public int countOn() {
        int n = 0;
        for (Module m : byId.values()) if (m.on()) n++;
        return n;
    }

    /** Ids known to the registry, for config sanitising. */
    public Set<String> ids() { return Collections.unmodifiableSet(byId.keySet()); }
}
