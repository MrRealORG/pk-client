package gg.pk.legacy.cosmetics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The PK cosmetics catalogue v2 (same 32 items as the 1.21 client), read from the shared pk-cosmetics.json through
 * {@link CosmeticEngine}. PK's own models and pixels, no Mojang or third-party art, no capes. Purely a look: no
 * gameplay effect, no hitbox change, never drawn through walls. The original ten keep their ids. Priced items are
 * unlocked in PK Launcher (owned list from client.settings). Pure Java so the equip rules are unit-tested.
 */
public final class Cosmetics {
    private Cosmetics() {}

    public enum Slot {
        HEAD("head", "Head"), ABOVE("above", "Above head"), NECK("neck", "Neck"), BACK("back", "Back"),
        AURA("aura", "Aura"), TRAIL("trail", "Trail"), PET("pet", "Companion"), EFFECT("effect", "Emote effect");
        public final String id, label;
        Slot(String id, String label) { this.id = id; this.label = label; }
        public static Slot byId(String id) {
            for (Slot s : values()) if (s.id.equals(id)) return s;
            return null;
        }
    }

    public static final class Cosmetic {
        public final String id, name, about, icon, rarity;
        public final Slot slot;
        public final int price;
        Cosmetic(String id, String name, String about, Slot slot, String icon, String rarity, int price) {
            this.id = id; this.name = name; this.about = about; this.slot = slot; this.icon = icon; this.rarity = rarity; this.price = price;
        }
        public boolean free() { return price <= 0; }
    }

    private static final Map<String, Cosmetic> BY_ID = new LinkedHashMap<String, Cosmetic>();

    static {
        for (CosmeticEngine.Item it : CosmeticEngine.catalog().items) {
            Slot s = Slot.byId(it.slot);
            if (s == null) continue;
            String icon = s == Slot.HEAD ? "star" : s == Slot.ABOVE ? "fullbright" : s == Slot.NECK ? "themes" : s == Slot.BACK ? "freelook"
                    : s == Slot.AURA ? "world" : s == Slot.TRAIL ? "speed" : s == Slot.PET ? "pk" : "party";
            BY_ID.put(it.id, new Cosmetic(it.id, it.name, it.about, s, icon, it.rarity, it.price));
        }
    }

    /** Free items, and priced items unlocked in PK Launcher. */
    public static boolean canWear(String id, java.util.Collection<String> owned) {
        Cosmetic c = get(id);
        return c != null && (c.free() || (owned != null && owned.contains(c.id)));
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
