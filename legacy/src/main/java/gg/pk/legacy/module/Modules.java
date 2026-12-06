package gg.pk.legacy.module;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The module catalogue the PK Menu shows as a tile grid: categories, search, favourites and per-module settings.
 * Pure Java (Java 8, no Minecraft classes) so the rules are unit-tested. Same categories and ideas as the 1.21 client.
 */
public final class Modules {
    public enum Category {
        ALL("All", "grid"), HUD("HUD", "hud"), COMBAT("Combat", "reach"), VISUAL("Visual", "freelook"),
        WORLD("World", "world"), UTILITY("Utility", "gear"), SOCIAL("Social", "party"), COSMETICS("Cosmetics", "star");
        public final String title, icon;
        Category(String title, String icon) { this.title = title; this.icon = icon; }
    }

    public interface Bool { boolean get(); }
    public interface SetBool { void set(boolean v); }
    public interface Int { int get(); }
    public interface SetInt { void set(int v); }
    public interface Str { String get(); }
    public interface SetStr { void set(String v); }

    /** A setting the generic settings panel can draw. */
    public abstract static class Setting {
        public final String label;
        Setting(String label) { this.label = label; }
    }

    public static final class Toggle extends Setting {
        public final Bool get; public final SetBool set;
        public Toggle(String label, Bool get, SetBool set) { super(label); this.get = get; this.set = set; }
    }

    public static final class Slider extends Setting {
        public final int min, max, step; public final String unit; public final Int get; public final SetInt set;
        public Slider(String label, int min, int max, int step, String unit, Int get, SetInt set) {
            super(label); this.min = min; this.max = max; this.step = Math.max(1, step); this.unit = unit; this.get = get; this.set = set;
        }
        public int clamp(int v) {
            v = Math.max(min, Math.min(max, v));
            return min + Math.round((v - min) / (float) step) * step;
        }
    }

    public static final class Choice extends Setting {
        public final String[] ids, labels; public final Str get; public final SetStr set;
        public Choice(String label, String[] ids, String[] labels, Str get, SetStr set) {
            super(label); this.ids = ids; this.labels = labels; this.get = get; this.set = set;
        }
        public int index() {
            String v = get.get();
            for (int i = 0; i < ids.length; i++) if (ids[i].equals(v)) return i;
            return 0;
        }
        public String next() { return ids[(index() + 1) % ids.length]; }
        public String currentLabel() { return labels[index()]; }
    }

    /** A button in the settings panel that opens an editor (HUD editor, crosshair editor, waypoints...). */
    public static final class Action extends Setting {
        public final Runnable run;
        public Action(String label, Runnable run) { super(label); this.run = run; }
    }

    public static final class Module {
        public final String id, name, about, icon, keywords, serverNote;
        public final Category category;
        public final Bool get; public final SetBool set;
        public final List<Setting> settings;

        public Module(String id, String name, String about, Category category, String icon, String keywords,
                      Bool get, SetBool set, List<Setting> settings, String serverNote) {
            this.id = id; this.name = name; this.about = about; this.category = category; this.icon = icon;
            this.keywords = keywords == null ? "" : keywords; this.get = get; this.set = set;
            this.settings = settings == null ? Collections.<Setting>emptyList() : settings; this.serverNote = serverNote;
        }

        public boolean on() {
            try { return get.get(); } catch (RuntimeException e) { return false; }
        }
        public void toggle() { set.set(!on()); }
        public boolean hasSettings() { return !settings.isEmpty(); }
    }

    private final Map<String, Module> byId = new LinkedHashMap<String, Module>();

    public Module add(Module m) {
        if (m.id == null || !m.id.matches("[a-z0-9_]+")) throw new IllegalArgumentException("bad module id: " + m.id);
        if (m.category == Category.ALL) throw new IllegalArgumentException("ALL is a view: " + m.id);
        if (byId.containsKey(m.id)) throw new IllegalArgumentException("duplicate module id: " + m.id);
        byId.put(m.id, m);
        return m;
    }

    public Module get(String id) { return byId.get(id); }
    public Collection<Module> all() { return Collections.unmodifiableCollection(byId.values()); }
    public int size() { return byId.size(); }

    public List<Module> in(Category c) {
        List<Module> out = new ArrayList<Module>();
        for (Module m : byId.values()) if (c == Category.ALL || m.category == c) out.add(m);
        return out;
    }

    public int count(Category c) { return in(c).size(); }

    /** Modules matching every word of the query (name, about, keywords, category, setting labels). */
    public List<Module> search(Category c, String query) {
        List<Module> base = in(c);
        if (query == null || query.trim().isEmpty()) return base;
        String[] words = query.toLowerCase(Locale.ROOT).trim().split("\\s+");
        List<Module> out = new ArrayList<Module>();
        for (Module m : base) {
            StringBuilder hay = new StringBuilder(m.name).append(' ').append(m.about).append(' ').append(m.keywords)
                    .append(' ').append(m.category.title);
            for (Setting s : m.settings) hay.append(' ').append(s.label);
            String h = hay.toString().toLowerCase(Locale.ROOT);
            boolean all = true;
            for (String w : words) if (!h.contains(w)) { all = false; break; }
            if (all) out.add(m);
        }
        return out;
    }

    /** Adds or removes {@code id} from favourites in place; true when it is now a favourite. */
    public static boolean toggleFavourite(List<String> favs, String id) {
        if (favs.remove(id)) return false;
        favs.add(id);
        return true;
    }

    /** Favourites first (in stored order), then the rest. */
    public static List<Module> favouritesFirst(List<Module> list, List<String> favs) {
        List<Module> out = new ArrayList<Module>();
        if (favs != null) for (String id : favs) for (Module m : list) if (m.id.equals(id) && !out.contains(m)) out.add(m);
        for (Module m : list) if (!out.contains(m)) out.add(m);
        return out;
    }
}
