package gg.pk.client.cosmetics;

import com.google.gson.JsonObject;
import gg.pk.client.bridge.BridgeMessages;
import gg.pk.client.bridge.PkBridge;
import gg.pk.client.config.PkConfig;
import gg.pk.client.pk.PkSocial;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;

import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Who wears what. Your own cosmetics come from config (and are shared with PK Launcher through the existing
 * client.settings sync, module id {@code cosmetics}); other players' come from the launcher's pk.players answer
 * (optional {@code cosmetics} field), only when "Show others' cosmetics" is on. Game thread only.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class CosmeticState {
    private CosmeticState() {}

    public static final String SYNC_ID = "cosmetics";

    private static Map<String, String> selfCache = Map.of();
    private static String selfKey = "";
    private static final Map<BridgeMessages.PkPlayer, Map<String, String>> OTHERS = new IdentityHashMap<>();

    /**
     * Another player's worn set plus their colours (cosmetics sync, pk.players {@code cosmeticColor} /
     * {@code cosmeticColors}). A read-only slot -> id map, so the render state keeps its plain Map type.
     */
    public static final class Worn extends java.util.AbstractMap<String, String> {
        private final Map<String, String> slots;
        private final Integer color;
        private final Map<String, Integer> colors;

        public Worn(Map<String, String> slots, Integer color, Map<String, Integer> colors) {
            this.slots = slots == null ? Map.of() : slots;
            this.color = color;
            this.colors = colors == null ? Map.of() : colors;
        }

        @Override public java.util.Set<Entry<String, String>> entrySet() { return slots.entrySet(); }
        @Override public String get(Object key) { return slots.get(key); }
        @Override public int size() { return slots.size(); }

        /** Primary tint for this slot (0xRRGGBB): per-slot colour, else the player's colour, else null (item colours). */
        public Integer tint(String slot) {
            Integer c = colors.get(slot);
            return c != null ? c : color;
        }

        /** Opaque ARGB colour for this slot: per-slot colour, else the player's colour, else {@code fallback}. */
        public int color(String slot, int fallback) {
            Integer c = colors.get(slot);
            if (c == null) c = color;
            return c == null ? fallback : (0xFF000000 | c);
        }
    }
    private static boolean applierAdded;

    /** Cosmetics to draw on {@code player} this frame. Never null; never allocates in the steady state. */
    public static Map<String, String> forPlayer(AbstractClientPlayerEntity player) {
        PkConfig c = PkConfig.get();
        if (!c.cosmetics || player == null) return Map.of();
        MinecraftClient mc = MinecraftClient.getInstance();
        UUID id = player.getUuid();
        boolean self = (mc.player != null && mc.player.getUuid().equals(id)) || id.equals(PkSocial.selfUuid());
        if (self) return own(c);
        if (!c.cosmeticsOthers) return Map.of();
        BridgeMessages.PkPlayer p = PkSocial.pkPlayer(id);
        if (p == null || p.cosmetics().isEmpty()) return Map.of();
        Map<String, String> m = OTHERS.get(p);
        if (m == null) {
            if (OTHERS.size() > 256) OTHERS.clear();
            m = new Worn(Cosmetics.sanitize(p.cosmetics()), p.cosmeticColor(), p.cosmeticColors());
            OTHERS.put(p, m);
        }
        return m;
    }

    private static Map<String, String> own(PkConfig c) {
        String key = c.cosmeticSlots + "|" + c.cosmeticColor + "|" + c.cosmeticColors;
        if (!key.equals(selfKey)) {
            selfKey = key;
            Map<String, Integer> cols = new java.util.HashMap<>();
            for (var e : c.cosmeticColors.entrySet()) {
                Integer v = gg.pk.client.util.Colors.parseHex(e.getValue());
                if (v != null) cols.put(e.getKey(), v & 0xFFFFFF);
            }
            Integer all = c.cosmeticColor == null || c.cosmeticColor.isEmpty() ? null : gg.pk.client.util.Colors.parseHex(c.cosmeticColor);
            selfCache = new Worn(Map.copyOf(c.cosmeticSlots), all == null ? null : all & 0xFFFFFF, cols);
        }
        return selfCache;
    }

    /** True when you may wear {@code id}: free, or unlocked in PK Launcher. */
    public static boolean canWear(String id) { return Cosmetics.canWear(id, PkConfig.get().cosmeticOwned); }

    /** Wear ({@code on}) or take off {@code id}. Wearing also turns cosmetics on. Locked items are refused. */
    public static void set(String id, boolean on) {
        PkConfig c = PkConfig.get();
        if (on && !canWear(id)) return;
        boolean worn = Cosmetics.worn(c.cosmeticSlots, id);
        if (on && worn && !c.cosmetics) { c.cosmetics = true; PkConfig.save(); publish(); return; }
        if (on != worn) toggle(id);
    }

    /** Equips or takes off {@code id}; saves and tells PK Launcher. Returns the new worn state. */
    public static boolean toggle(String id) {
        PkConfig c = PkConfig.get();
        boolean worn;
        if (Cosmetics.worn(c.cosmeticSlots, id)) { Cosmetics.unequip(c.cosmeticSlots, id); worn = false; }
        else {
            if (!canWear(id)) return false;
            Cosmetics.equip(c.cosmeticSlots, id); worn = true; c.cosmetics = true;
        }
        PkConfig.save();
        publish();
        Cosmetics.Cosmetic cos = Cosmetics.get(id);
        PkBridge b = PkSocial.bridge();
        if (cos != null && b != null && b.isConnected() && b.hasFeature("cosmetics")) {
            JsonObject msg = new JsonObject();
            msg.addProperty("type", "cosmetics.equip");
            msg.addProperty("id", "pkc-" + Long.toHexString(System.nanoTime()));
            msg.addProperty("slot", cos.slot().id);
            if (worn) msg.addProperty("itemId", "builtin:" + id); else msg.add("itemId", com.google.gson.JsonNull.INSTANCE);
            b.send(msg);
        }
        return worn;
    }

    /** Shares your equipped set with PK Launcher (client.settings, module "cosmetics"). */
    public static void publish() {
        PkConfig c = PkConfig.get();
        JsonObject eq = new JsonObject();
        for (var e : new LinkedHashMap<>(c.cosmeticSlots).entrySet()) eq.addProperty(e.getKey(), e.getValue());
        JsonObject s = new JsonObject();
        s.add("equipped", eq);
        s.addProperty("showOthers", c.cosmeticsOthers);
        s.addProperty("color", c.cosmeticColor);
        JsonObject cols = new JsonObject();
        for (var e : new LinkedHashMap<>(c.cosmeticColors).entrySet()) cols.addProperty(e.getKey(), e.getValue());
        s.add("colors", cols);
        s.addProperty("reduced", c.cosmeticsReduced);
        if (PkSocial.settings() != null) PkSocial.settings().moduleChanged(SYNC_ID, c.cosmetics, s, System.currentTimeMillis());
    }

    /** Applies the launcher's copy of the cosmetics module (client.settings). Registered once. */
    public static void init() {
        if (applierAdded || PkSocial.settings() == null) return;
        applierAdded = true;
        PkSocial.settings().addApplier(CosmeticState::applyRemote);
    }

    static void applyRemote(JsonObject s) {
        JsonObject modules = s.has("modules") && s.get("modules").isJsonObject() ? s.getAsJsonObject("modules") : null;
        if (modules == null || !modules.has(SYNC_ID) || !modules.get(SYNC_ID).isJsonObject()) return;
        JsonObject m = modules.getAsJsonObject(SYNC_ID);
        PkConfig c = PkConfig.get();
        if (m.has("enabled") && m.get("enabled").isJsonPrimitive() && m.getAsJsonPrimitive("enabled").isBoolean()) c.cosmetics = m.get("enabled").getAsBoolean();
        JsonObject st = m.has("settings") && m.get("settings").isJsonObject() ? m.getAsJsonObject("settings") : null;
        if (st != null && st.has("equipped") && st.get("equipped").isJsonObject()) {
            Map<String, String> raw = new LinkedHashMap<>();
            for (var e : st.getAsJsonObject("equipped").entrySet())
                if (e.getValue().isJsonPrimitive()) raw.put(e.getKey(), e.getValue().getAsString());
            c.cosmeticSlots = new java.util.HashMap<>(Cosmetics.sanitize(raw));
        }
        if (st != null && st.has("owned") && st.get("owned").isJsonArray()) {
            java.util.List<String> owned = new java.util.ArrayList<>();
            for (var e : st.getAsJsonArray("owned"))
                if (e.isJsonPrimitive() && Cosmetics.get(e.getAsString()) != null && owned.size() < 256) owned.add(Cosmetics.get(e.getAsString()).id());
            c.cosmeticOwned = owned;
        }
        // never keep a locked priced item on (e.g. the launcher's "try on" or an outfit with an item you don't own)
        c.cosmeticSlots.values().removeIf(id -> !Cosmetics.canWear(id, c.cosmeticOwned));
        if (st != null && st.has("colors") && st.get("colors").isJsonObject()) {
            java.util.Map<String, String> cols = new java.util.HashMap<>();
            for (var e : st.getAsJsonObject("colors").entrySet())
                if (Cosmetics.Slot.byId(e.getKey()) != null && e.getValue().isJsonPrimitive()
                        && gg.pk.client.util.Colors.parseHex(e.getValue().getAsString()) != null) cols.put(e.getKey(), e.getValue().getAsString());
            c.cosmeticColors = cols;
        }
        if (st != null && st.has("reduced") && st.get("reduced").isJsonPrimitive()) c.cosmeticsReduced = st.get("reduced").getAsBoolean();
        if (st != null && st.has("showOthers") && st.get("showOthers").isJsonPrimitive()) c.cosmeticsOthers = st.get("showOthers").getAsBoolean();
        if (st != null && st.has("color") && st.get("color").isJsonNull()) c.cosmeticColor = "";
        if (st != null && st.has("color") && st.get("color").isJsonPrimitive()) {
            String v = st.get("color").getAsString();
            if (v.isEmpty() || gg.pk.client.util.Colors.parseHex(v) != null) c.cosmeticColor = v;
        }
        PkConfig.saveSoon();
    }
}
