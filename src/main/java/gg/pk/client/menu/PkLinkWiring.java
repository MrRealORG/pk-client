package gg.pk.client.menu;

import com.google.gson.JsonObject;
import gg.pk.client.config.PkConfig;
import gg.pk.client.hud.HudElement;
import gg.pk.client.link.PkLink;
import gg.pk.client.pk.Pk;
import gg.pk.client.pk.PkPartyHud;
import gg.pk.client.pk.PkSocial;

import java.util.ArrayList;
import java.util.List;

/**
 * Glue between the menu's {@link PkLink} seam and the protocol-2 bridge API ({@link Pk}, feat/bridge-v2).
 * Status chip, title-screen profile corner, party HUD and settings sync all read the real bridge from here.
 * OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class PkLinkWiring {
    private static boolean applying;
    private static int partyRev = Integer.MIN_VALUE;
    private static List<PkLink.PartyMember> partyCache = List.of();

    private PkLinkWiring() {}

    public static void install() {
        PkLink.setBridgeStatus(Pk::connected);
        PkLink.setProfileSource(() -> {
            PkSocial.View v = Pk.self();
            return v == null ? null : new PkLink.PkProfile(v.pkUsername, v.roleId(), v.level == null ? 0 : v.level);
        });
        // party list rebuilt only when the bridge's party data changes (the HUD reads it every tick)
        PkLink.setPartySource(() -> {
            int rev = Pk.partyRevision() * 31 + Pk.partyCount();
            if (rev != partyRev) {
                partyRev = rev;
                List<PkLink.PartyMember> l = new ArrayList<>();
                for (int i = 0; i < Pk.partyCount(); i++) {
                    PkPartyHud.Member m = Pk.party(i);
                    if (m != null) l.add(new PkLink.PartyMember(m.name.isEmpty() ? m.pkUsername : m.name, m.leader, false, false));
                }
                partyCache = List.copyOf(l);
            }
            return partyCache;
        });
        // local change -> client.settings.set (the bridge debounces and only sends real changes)
        PkLink.setSettingsSync(json -> {
            if (applying) return;
            try { Pk.publishSettings(toShared()); } catch (RuntimeException ignored) { }
        });
        // launcher change -> apply module switches, no echo
        Pk.onSettings(PkLinkWiring::apply);
    }

    /** The menu's state in the docs/BRIDGE.md §5.2 shape. */
    static JsonObject toShared() {
        PkConfig c = PkConfig.get();
        JsonObject o = new JsonObject();
        o.addProperty("version", 1);
        String preset = switch (c.playstyle) { case "pvp" -> "pvp"; case "performance" -> "max_fps"; default -> null; };
        if ("streamer".equals(c.hudPreset)) preset = "streamer";
        if (preset == null) o.add("preset", com.google.gson.JsonNull.INSTANCE); else o.addProperty("preset", preset);
        JsonObject modules = new JsonObject();
        for (ModuleRegistry.Module m : PkModules.registry().all()) {
            JsonObject e = new JsonObject();
            e.addProperty("enabled", m.on());
            modules.add(m.id(), e);
        }
        o.add("modules", modules);
        JsonObject hud = new JsonObject();
        for (HudElement e : HudElement.VALUES) {
            JsonObject h = new JsonObject();
            float[] v = c.hudLayout.get(e.id);
            if (v != null) { h.addProperty("x", v[0]); h.addProperty("y", v[1]); h.addProperty("scale", v[2]); }
            h.addProperty("enabled", e.enabled());
            hud.add(e.id, h);
        }
        o.add("hud", hud);
        return o;
    }

    static void apply(JsonObject settings) {
        if (settings == null || !settings.has("modules") || !settings.get("modules").isJsonObject()) return;
        applying = true;
        try {
            JsonObject mods = settings.getAsJsonObject("modules");
            ModuleRegistry reg = PkModules.registry();
            for (String id : mods.keySet()) {
                ModuleRegistry.Module m = reg.get(id);
                var e = mods.get(id);
                if (m == null || !e.isJsonObject() || !e.getAsJsonObject().has("enabled")) continue;
                boolean want = e.getAsJsonObject().get("enabled").getAsBoolean();
                if (m.on() != want) m.set().accept(want);
            }
        } catch (RuntimeException ignored) {
        } finally {
            applying = false;
        }
    }
}
