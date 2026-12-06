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
        String key = c.cosmeticSlots.toString();
        if (!key.equals(selfKey)) {
            selfKey = key;
            selfCache = Map.copyOf(c.cosmeticSlots);
        }
        return selfCache;
    }

    /** Wear ({@code on}) or take off {@code id}. Wearing also turns cosmetics on. */
    public static void set(String id, boolean on) {
        PkConfig c = PkConfig.get();
        boolean worn = Cosmetics.worn(c.cosmeticSlots, id);
        if (on && worn && !c.cosmetics) { c.cosmetics = true; PkConfig.save(); publish(); return; }
        if (on != worn) toggle(id);
    }

    /** Equips or takes off {@code id}; saves and tells PK Launcher. Returns the new worn state. */
    public static boolean toggle(String id) {
        PkConfig c = PkConfig.get();
        boolean worn;
        if (Cosmetics.worn(c.cosmeticSlots, id)) { Cosmetics.unequip(c.cosmeticSlots, id); worn = false; }
        else { Cosmetics.equip(c.cosmeticSlots, id); worn = true; c.cosmetics = true; }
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
        if (st != null && st.has("showOthers") && st.get("showOthers").isJsonPrimitive()) c.cosmeticsOthers = st.get("showOthers").getAsBoolean();
        if (st != null && st.has("color") && st.get("color").isJsonPrimitive()
                && gg.pk.client.util.Colors.parseHex(st.get("color").getAsString()) != null) c.cosmeticColor = st.get("color").getAsString();
        PkConfig.saveSoon();
    }
}
