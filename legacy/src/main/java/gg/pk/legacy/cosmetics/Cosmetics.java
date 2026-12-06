package gg.pk.legacy.cosmetics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The ten original PK cosmetics (same set as the 1.21 client): simple shapes defined in code, no Mojang or
 * third-party art, no capes. Purely a look: no gameplay effect, no hitbox change, never drawn through walls.
 * Pure Java so the equip rules are unit-tested.
 */
public final class Cosmetics {
    private Cosmetics() {}

    public enum Slot {
        HEAD("head", "Head"), ABOVE("above", "Above head"), NECK("neck", "Neck"), BACK("back", "Back"),
        AURA("aura", "Aura"), PET("pet", "Pet");
        public final String id, label;
        Slot(String id, String label) { this.id = id; this.label = label; }
        public static Slot byId(String id) {
            for (Slot s : values()) if (s.id.equals(id)) return s;
            return null;
        }
    }

    public static final class Cosmetic {
        public final String id, name, about, icon;
        public final Slot slot;
        Cosmetic(String id, String name, String about, Slot slot, String icon) {
            this.id = id; this.name = name; this.about = about; this.slot = slot; this.icon = icon;
        }
    }

    private static final Map<String, Cosmetic> BY_ID = new LinkedHashMap<String, Cosmetic>();

    private static void add(String id, String name, String about, Slot slot, String icon) {
        BY_ID.put(id, new Cosmetic(id, name, about, slot, icon));
    }

    static {
        add("top_hat", "Top Hat", "A tall hat with a colour band", Slot.HEAD, "star");
        add("frost_crown", "Frost Crown", "Pale crown with coloured gems", Slot.HEAD, "star");
        add("cat_ears", "Cat Ears", "Two soft ears", Slot.HEAD, "party");
        add("headphones", "Headphones", "Studio headphones", Slot.HEAD, "keysounds");
        add("halo", "Halo", "A turning ring of light above your head", Slot.ABOVE, "fullbright");
        add("scarf", "Scarf", "A knitted scarf with a hanging end", Slot.NECK, "themes");
        add("backpack", "Backpack", "Explorer pack with a pocket", Slot.BACK, "items");
        add("voxel_wings", "Voxel Wings", "Blocky wings that flap gently (not a cape)", Slot.BACK, "freelook");
        add("orbit", "Orbit", "Three small cubes circling you", Slot.AURA, "world");
        add("cube_buddy", "Cube Buddy", "A little floating cube friend", Slot.PET, "pk");
    }

    public static List<Cosmetic> all() { return Collections.unmodifiableList(new ArrayList<Cosmetic>(BY_ID.values())); }

    public static Cosmetic get(String id) { return id == null ? null : BY_ID.get(id.toLowerCase(Locale.ROOT)); }

    public static boolean validEquip(String slotId, String id) {
        Cosmetic c = get(id);
        return c != null && c.slot.id.equals(slotId);
    }

    public static boolean equip(Map<String, String> slots, String id) {
        Cosmetic c = get(id);
        if (c == null) return false;
        String old = slots.put(c.slot.id, c.id);
        return !c.id.equals(old);
    }

    public static boolean unequip(Map<String, String> slots, String id) {
        Cosmetic c = get(id);
        if (c == null || !c.id.equals(slots.get(c.slot.id))) return false;
        slots.remove(c.slot.id);
        return true;
    }

    public static boolean worn(Map<String, String> slots, String id) {
        Cosmetic c = get(id);
        return c != null && slots != null && c.id.equals(slots.get(c.slot.id));
    }

    /** Cleans a slot map from the launcher: known cosmetics in their own slot only; "builtin:" prefix accepted. */
    public static Map<String, String> sanitize(Map<String, String> raw) {
        Map<String, String> out = new LinkedHashMap<String, String>();
        if (raw == null) return out;
        for (Map.Entry<String, String> e : raw.entrySet()) {
            if (e.getKey() == null || e.getValue() == null) continue;
            String v = e.getValue().startsWith("builtin:") ? e.getValue().substring(8) : e.getValue();
            String k = e.getKey().toLowerCase(Locale.ROOT);
            if (validEquip(k, v)) out.put(k, v.toLowerCase(Locale.ROOT));
            if (out.size() >= Slot.values().length) break;
        }
        return out;
    }
}
