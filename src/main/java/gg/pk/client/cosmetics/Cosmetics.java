package gg.pk.client.cosmetics;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The built-in PK cosmetics: ten original 3D pieces made of simple shapes, drawn by {@link CosmeticRenderer}.
 * Pure Java (no Minecraft classes) so the catalogue and the equip rules are unit-tested.
 *
 * <p>Rules (docs/CLIENT.md 4.8): purely a look, no gameplay effect, no hitbox change, never shown through walls.
 * No capes: PK never gives or sells capes; capes in game are only the official ones the account owns. Every
 * model here is PK's own geometry (boxes defined in code) and uses no Mojang or third-party art.
 */
public final class Cosmetics {
    private Cosmetics() {}

    /** Where a cosmetic sits. One cosmetic per slot. */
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

    /** One cosmetic. {@code id} is lower-case [a-z0-9_]; {@code icon} is a PK menu icon name. */
    public record Cosmetic(String id, String name, String about, Slot slot, String icon) {}

    private static final Map<String, Cosmetic> BY_ID = new LinkedHashMap<>();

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

    /** All ten, in menu order. */
    public static List<Cosmetic> all() { return List.copyOf(BY_ID.values()); }

    public static Cosmetic get(String id) { return id == null ? null : BY_ID.get(id.toLowerCase(Locale.ROOT)); }

    /** True when {@code id} is a known cosmetic that belongs in {@code slotId}. */
    public static boolean validEquip(String slotId, String id) {
        Cosmetic c = get(id);
        return c != null && c.slot().id.equals(slotId);
    }

    /** Equips {@code id} in its slot (replacing what was there). Unknown ids change nothing. Returns true on change. */
    public static boolean equip(Map<String, String> slots, String id) {
        Cosmetic c = get(id);
        if (c == null) return false;
        String old = slots.put(c.slot().id, c.id());
        return !c.id().equals(old);
    }

    /** Takes {@code id} off if it is worn. Returns true on change. */
    public static boolean unequip(Map<String, String> slots, String id) {
        Cosmetic c = get(id);
        if (c == null) return false;
        return slots.remove(c.slot().id, c.id());
    }

    public static boolean worn(Map<String, String> slots, String id) {
        Cosmetic c = get(id);
        return c != null && c.id().equals(slots.get(c.slot().id));
    }

    /**
     * Cleans a slot map that came from the launcher (another player's cosmetics): only known cosmetics in their own
     * slot, at most one per slot. A {@code builtin:} prefix is accepted. Never null.
     */
    public static Map<String, String> sanitize(Map<String, String> raw) {
        if (raw == null || raw.isEmpty()) return Map.of();
        Map<String, String> out = new LinkedHashMap<>();
        for (var e : raw.entrySet()) {
            if (e.getKey() == null || e.getValue() == null) continue;
            String v = e.getValue().startsWith("builtin:") ? e.getValue().substring(8) : e.getValue();
            String k = e.getKey().toLowerCase(Locale.ROOT);
            if (validEquip(k, v)) out.put(k, v.toLowerCase(Locale.ROOT));
            if (out.size() >= Slot.values().length) break;
        }
        return Collections.unmodifiableMap(out);
    }
}
