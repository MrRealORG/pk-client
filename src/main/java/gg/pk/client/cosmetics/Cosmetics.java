package gg.pk.client.cosmetics;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The PK cosmetics catalogue (v2, 29 items in 8 slots), read from the shared pk-cosmetics.json through
 * {@link CosmeticEngine}. Pure Java (no Minecraft classes) so the catalogue and the equip rules are unit-tested.
 *
 * <p>Rules (docs/CLIENT.md 4.8): purely a look, no gameplay effect, no hitbox change, never shown through walls.
 * No capes: PK never gives or sells capes. Every model is PK's own geometry and pixels. The original ten keep their
 * ids (rebuilt models), so sets saved before round 2 still work. Items with a price are unlocked with PK Coins in
 * PK Launcher; the launcher tells the game what you own ({@code owned} in the cosmetics settings).
 */
public final class Cosmetics {
    private Cosmetics() {}

    /** Where a cosmetic sits. One cosmetic per slot. */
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

    /** One cosmetic. {@code id} is lower-case [a-z0-9_]; {@code icon} is a PK menu icon name. */
    public record Cosmetic(String id, String name, String about, Slot slot, String icon, String rarity, int price,
                           boolean animated, boolean starter) {
        public boolean free() { return price <= 0; }
    }

    private static final Map<String, Cosmetic> BY_ID = new LinkedHashMap<>();

    static {
        for (CosmeticEngine.Item it : CosmeticEngine.catalog().items) {
            Slot s = Slot.byId(it.slot);
            if (s == null) continue;
            BY_ID.put(it.id, new Cosmetic(it.id, it.name, it.about, s, iconFor(s), it.rarity, it.price, it.animated, it.starter));
        }
    }

    private static String iconFor(Slot s) {
        return switch (s) {
            case HEAD -> "star"; case ABOVE -> "fullbright"; case NECK -> "themes"; case BACK -> "freelook";
            case AURA -> "world"; case TRAIL -> "speed"; case PET -> "pk"; case EFFECT -> "party";
        };
    }

    /** All of them, in menu order (the original ten first). */
    public static List<Cosmetic> all() { return List.copyOf(BY_ID.values()); }

    public static Cosmetic get(String id) { return id == null ? null : BY_ID.get(id.toLowerCase(Locale.ROOT)); }

    /** The engine item (model) for an id, or null. */
    public static CosmeticEngine.Item model(String id) { return CosmeticEngine.catalog().get(id); }

    /** True when {@code id} is a known cosmetic that belongs in {@code slotId}. */
    public static boolean validEquip(String slotId, String id) {
        Cosmetic c = get(id);
        return c != null && c.slot().id.equals(slotId);
    }

    /** Free items, and priced items you unlocked in PK Launcher. */
    public static boolean canWear(String id, Collection<String> owned) {
        Cosmetic c = get(id);
        return c != null && (c.free() || (owned != null && owned.contains(c.id())));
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

    /** Ids of the original ten (pre round 2), all free. */
    public static List<String> starters() {
        List<String> out = new ArrayList<>();
        for (Cosmetic c : BY_ID.values()) if (c.starter()) out.add(c.id());
        return out;
    }
}
