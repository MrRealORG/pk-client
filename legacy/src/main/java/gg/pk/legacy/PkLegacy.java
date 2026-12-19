package gg.pk.legacy;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gg.pk.legacy.bridge.PkBridge;
import gg.pk.legacy.bridge.Protocol;
import gg.pk.legacy.bridge.SettingsSync;
import gg.pk.legacy.config.PkConfig;
import gg.pk.legacy.cosmetics.CosmeticEngine;
import gg.pk.legacy.cosmetics.Cosmetics;
import gg.pk.legacy.hud.Hud;
import gg.pk.legacy.hud.Toasts;
import gg.pk.legacy.module.ModuleCatalog;
import gg.pk.legacy.module.Modules;
import gg.pk.legacy.mods.Features;
import gg.pk.legacy.screen.HudEditorScreen;
import gg.pk.legacy.screen.PkMenuScreen;
import gg.pk.legacy.util.Colors;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.player.PlayerEntity;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;

/**
 * PK Client for Minecraft 1.8.9 (Legacy Fabric). Same product as the 1.21 client: PK Menu, HUD + drag editor, fair
 * modules, 10 original cosmetics, and the PK Launcher bridge (docs/BRIDGE.md). Strictly no cheats.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class PkLegacy implements ClientModInitializer {
    public static final Logger LOG = LogManager.getLogger("PK Client");
    public static final String VERSION = "0.5.1-legacy";
    public static final String CATEGORY = "PK Client";

    public static KeyBinding keyMenu, keyZoom, keyFreelook, keyHudEditor, keyWaypoint;
    public static final Modules MODULES = new Modules();

    private static final ConcurrentLinkedQueue<Runnable> GAME_TASKS = new ConcurrentLinkedQueue<Runnable>();
    private static PkBridge bridge;
    private static SettingsSync sync;

    // launcher state (game thread)
    private static Integer launcherAccent;
    private static Protocol.PkProfile pkProfile = Protocol.PkProfile.SIGNED_OUT;
    private static String mcName;
    private static List<Protocol.Account> accounts = new ArrayList<Protocol.Account>();
    private static Long coins;
    private static final Map<UUID, Map<String, String>> OTHERS = new HashMap<UUID, Map<String, String>>();
    private static final Set<UUID> ASKED = new HashSet<UUID>();
    private static int ticks;
    private static boolean wasSprintDown, wasSneakDown;

    @Override
    public void onInitializeClient() {
        PkConfig.load(FabricLoader.getInstance().getConfigDir().toFile());
        ModuleCatalog.register(MODULES);
        sync = new SettingsSync(new SettingsSync.Sender() {
            @Override public boolean send(JsonObject s) { return bridge != null && bridge.sendClientSettings(s); }
        });
        sync.setApplier(new SettingsSync.Applier() {
            @Override public void apply(JsonObject s) { applyLauncherSettings(s); }
        });
        bridge = new PkBridge(new Executor() {
            @Override public void execute(Runnable r) { GAME_TASKS.add(r); }
        }, new PkBridge.Listener() {
            @Override public void onMessage(String type, JsonObject msg) { onBridgeMessage(type, msg); }
            @Override public void onState(PkBridge.State state) {
                if (state == PkBridge.State.CONNECTED) Toasts.show("PK Launcher", "Connected");
            }
        }, VERSION);
        bridge.start();
        LOG.info("PK Client {} for Minecraft 1.8.9 ready (bridge: {})", VERSION, bridge.state());
    }

    /** Key bindings, added to the vanilla Controls list (category "PK Client") by GameOptionsMixin. */
    public static KeyBinding[] keyBindings() {
        if (keyMenu == null) {
            keyMenu = new KeyBinding("key.pk.menu", Keyboard.KEY_RSHIFT, CATEGORY);
            keyZoom = new KeyBinding("key.pk.zoom", Keyboard.KEY_C, CATEGORY);
            keyFreelook = new KeyBinding("key.pk.freelook", Keyboard.KEY_LMENU, CATEGORY);
            keyHudEditor = new KeyBinding("key.pk.hud_editor", Keyboard.KEY_NONE, CATEGORY);
            keyWaypoint = new KeyBinding("key.pk.waypoint", Keyboard.KEY_NONE, CATEGORY);
        }
        return new KeyBinding[]{keyMenu, keyZoom, keyFreelook, keyHudEditor, keyWaypoint};
    }

    public static PkBridge bridge() { return bridge; }
    public static SettingsSync sync() { return sync; }
    public static Protocol.PkProfile pkProfile() { return pkProfile; }
    public static String mcName() { return mcName; }
    public static List<Protocol.Account> accounts() { return accounts; }
    public static Long coins() { return coins; }

    /** PK Colours accent: the launcher theme when "follow launcher" is on, else the player's pick (indigo default). */
    public static int accent() {
        PkConfig c = PkConfig.get();
        if (c.followLauncherTheme && launcherAccent != null) return 0xFF000000 | launcherAccent;
        return Colors.parse(c.accent, Colors.ACCENT);
    }

    /** Called at the end of every client tick (MinecraftClientMixin). */
    public static void tick() {
        Runnable r;
        while ((r = GAME_TASKS.poll()) != null) {
            try { r.run(); } catch (RuntimeException e) { LOG.debug("PK task failed", e); }
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        ticks++;
        if (keyMenu == null) return;
        if (mc.currentScreen == null && mc.player != null) {
            while (keyMenu.wasPressed()) mc.setScreen(new PkMenuScreen(null));
            while (keyHudEditor.wasPressed()) mc.setScreen(new HudEditorScreen(null));
            while (keyWaypoint.wasPressed()) {
                if (Features.addWaypointHere("Waypoint " + (PkConfig.get().waypointList.size() + 1)) != null) {
                    Toasts.show("Waypoint saved", "Open PK Menu > Waypoints to rename it");
                }
            }
        }
        Features.setZooming(keyZoom.isPressed() && mc.currentScreen == null);
        Features.setFreelook(keyFreelook.isPressed());
        // toggle sprint / sneak: a press of the vanilla key flips the toggle (the key itself still works)
        boolean sprintDown = mc.options.sprintKey.getCode() != 0 && isRawDown(mc.options.sprintKey.getCode());
        boolean sneakDown = mc.options.sneakKey.getCode() != 0 && isRawDown(mc.options.sneakKey.getCode());
        if (mc.currentScreen == null) {
            if (sprintDown && !wasSprintDown) Features.onSprintKey();
            if (sneakDown && !wasSneakDown) Features.onSneakKey();
        }
        wasSprintDown = sprintDown;
        wasSneakDown = sneakDown;
        Features.tick();
        if (sync != null) sync.tick(System.currentTimeMillis());
        if (bridge != null && bridge.isConnected()) {
            if (ticks % 100 == 0) {
                ServerInfo s = mc.getCurrentServerEntry();
                String server = s != null ? s.address : (mc.isInSingleplayer() ? "Singleplayer" : null);
                String screen = mc.currentScreen == null ? "game" : mc.currentScreen.getClass().getSimpleName();
                bridge.sendGameStatus(server, MinecraftClient.getCurrentFps(), Protocol.limit(screen, 32), Hud.ping(mc));
            }
            if (ticks % 200 == 0 && mc.world != null && PkConfig.get().cosmeticsShowOthers) lookupPlayers(mc);
        }
    }

    private static boolean isRawDown(int code) {
        try {
            if (code < 0) return org.lwjgl.input.Mouse.isButtonDown(code + 100);
            return Keyboard.isKeyDown(code);
        } catch (Throwable t) {
            return false;
        }
    }

    private static void lookupPlayers(MinecraftClient mc) {
        List<String> ids = new ArrayList<String>();
        for (Object o : mc.world.playerEntities) {
            if (!(o instanceof PlayerEntity)) continue;
            UUID u = ((PlayerEntity) o).getUuid();
            if (u == null || u.equals(mc.player.getUuid()) || ASKED.contains(u)) continue;
            ASKED.add(u);
            ids.add(u.toString());
            if (ids.size() >= Protocol.MAX_LOOKUP_UUIDS) break;
        }
        if (!ids.isEmpty()) bridge.lookupPlayers(ids);
        if (ASKED.size() > 2000) ASKED.clear();
    }

    /** Cosmetics a player wears: own from config, others from the launcher's pk.players answer. */
    public static Map<String, String> cosmeticsFor(PlayerEntity p) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null && p.getUuid().equals(mc.player.getUuid())) return PkConfig.get().cosmetics;
        if (!PkConfig.get().cosmeticsShowOthers) return null;
        return OTHERS.get(p.getUuid());
    }

    // ------------------------------------------------------------------ bridge messages (game thread)

    private static void onBridgeMessage(String type, JsonObject o) {
        if ("theme".equals(type) || "theme.changed".equals(type)) {
            Integer a = Protocol.themeAccent(o);
            if (a != null) launcherAccent = a;
        } else if ("profile".equals(type)) {
            mcName = Protocol.limit(Protocol.str(o, "name"), 16);
        } else if ("pk.profile".equals(type) || "pk.profile.changed".equals(type)) {
            pkProfile = Protocol.pkProfile(o);
        } else if ("account.list".equals(type)) {
            accounts = Protocol.accounts(o);
        } else if ("coins".equals(type) || "coins.changed".equals(type)) {
            Integer c = Protocol.integer(o, "balance");
            if (c != null && c >= 0) coins = (long) c;
        } else if ("client.settings".equals(type)) {
            JsonObject s = Protocol.obj(o, "settings");
            if (s != null) { sync.onRemote(s); applyCosmetics(s); }
        } else if ("skin.apply.result".equals(type) || "account.switch.result".equals(type)) {
            boolean ok = Protocol.bool(o, "ok");
            String msg = Protocol.limit(Protocol.str(o, "message"), 80);
            Toasts.show(ok ? ("skin.apply.result".equals(type) ? "Skin changed" : "Account switched") : "Couldn't do that",
                    msg == null ? (ok ? "Done." : "Try again from PK Launcher.") : msg);
            if (ok && "account.switch.result".equals(type)) bridge.request("account.list");
        } else if ("pk.players".equals(type)) {
            for (JsonElement e : arrOrEmpty(o, "players")) {
                if (!e.isJsonObject()) continue;
                JsonObject p = e.getAsJsonObject();
                String uuid = Protocol.str(p, "uuid");
                if (!Protocol.isUuid(uuid)) continue;
                JsonObject cos = Protocol.obj(p, "cosmetics");
                if (cos == null) continue;
                Map<String, String> raw = new LinkedHashMap<String, String>();
                for (Map.Entry<String, JsonElement> c : cos.entrySet()) {
                    if (raw.size() >= 8) break;
                    JsonElement v = c.getValue();
                    if (v != null && v.isJsonPrimitive() && v.getAsJsonPrimitive().isString()) raw.put(c.getKey(), v.getAsString());
                }
                String u = Protocol.undashed(uuid);
                UUID id = UUID.fromString(u.substring(0, 8) + "-" + u.substring(8, 12) + "-" + u.substring(12, 16) + "-"
                        + u.substring(16, 20) + "-" + u.substring(20));
                OTHERS.put(id, Cosmetics.sanitize(raw));
            }
        } else if ("error".equals(type)) {
            String msg = Protocol.limit(Protocol.str(o, "message"), 80);
            String forType = Protocol.str(o, "for");
            if (msg != null && forType != null && !"pk.players.lookup".equals(forType)) Toasts.show("PK Launcher", msg);
        }
    }

    /** Cosmetics v2 from the launcher (client.settings module "cosmetics"): unlocks, per-slot colours, reduce. */
    static void applyCosmetics(JsonObject s) {
        JsonObject m = Protocol.obj(Protocol.obj(s, "modules"), "cosmetics");
        JsonObject st = m == null ? null : Protocol.obj(m, "settings");
        if (st == null) return;
        PkConfig c = PkConfig.get();
        if (st.has("owned") && st.get("owned").isJsonArray()) {
            java.util.List<String> owned = new java.util.ArrayList<String>();
            for (JsonElement e : st.getAsJsonArray("owned"))
                if (e.isJsonPrimitive() && Cosmetics.get(e.getAsString()) != null && owned.size() < 256) owned.add(Cosmetics.get(e.getAsString()).id);
            c.cosmeticOwned = owned;
        }
        JsonObject cols = Protocol.obj(st, "colors");
        if (cols != null) {
            Map<String, String> out = new LinkedHashMap<String, String>();
            for (Map.Entry<String, JsonElement> e : cols.entrySet())
                if (Cosmetics.Slot.byId(e.getKey()) != null && e.getValue().isJsonPrimitive() && CosmeticEngine.hex(e.getValue().getAsString(), -1) >= 0)
                    out.put(e.getKey(), e.getValue().getAsString());
            c.cosmeticColors = out;
        }
        if (st.has("reduced") && st.get("reduced").isJsonPrimitive()) c.cosmeticsReduced = st.get("reduced").getAsBoolean();
        if (st.has("equipped") && st.get("equipped").isJsonObject()) {
            Map<String, String> raw = new LinkedHashMap<String, String>();
            for (Map.Entry<String, JsonElement> e : st.getAsJsonObject("equipped").entrySet())
                if (e.getValue().isJsonPrimitive()) raw.put(e.getKey(), e.getValue().getAsString());
            Map<String, String> clean = Cosmetics.sanitize(raw);
            java.util.Iterator<Map.Entry<String, String>> it = clean.entrySet().iterator();
            while (it.hasNext()) if (!Cosmetics.canWear(it.next().getValue(), c.cosmeticOwned)) it.remove();
            c.cosmetics = clean;
        }
    }

    private static Iterable<JsonElement> arrOrEmpty(JsonObject o, String k) {
        com.google.gson.JsonArray a = Protocol.arr(o, k);
        return a == null ? Collections.<JsonElement>emptyList() : a;
    }

    /** Applies the launcher's client.settings: module on/off for modules we have, HUD positions. Never echoes. */
    private static void applyLauncherSettings(JsonObject s) {
        JsonObject modules = Protocol.obj(s, "modules");
        if (modules != null) for (Map.Entry<String, JsonElement> e : modules.entrySet()) {
            Modules.Module m = MODULES.get(ModuleCatalog.fromLauncherId(e.getKey()));
            if (m == null || !e.getValue().isJsonObject()) continue;
            JsonObject mo = e.getValue().getAsJsonObject();
            if (mo.has("enabled") && mo.get("enabled").isJsonPrimitive()) {
                boolean on = mo.get("enabled").getAsBoolean();
                if (m.on() != on) m.set.set(on);
            }
        }
        JsonObject hud = Protocol.obj(s, "hud");
        if (hud != null) for (String id : Hud.IDS) {
            JsonObject w = Protocol.obj(hud, id);
            if (w == null) continue;
            PkConfig.Widget wd = PkConfig.get().widget(id);
            Float x = num(w, "x"), y = num(w, "y"), sc = num(w, "scale");
            if (x != null) wd.x = Math.max(0, Math.min(1, x));
            if (y != null) wd.y = Math.max(0, Math.min(1, y));
            if (sc != null) wd.scale = Math.max(0.5f, Math.min(3f, sc));
            if (w.has("enabled") && w.get("enabled").isJsonPrimitive()) wd.enabled = w.get("enabled").getAsBoolean();
        }
        PkConfig.save();
    }

    private static Float num(JsonObject o, String k) {
        JsonElement e = o.get(k);
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) return null;
        float f = e.getAsFloat();
        return Float.isNaN(f) || Float.isInfinite(f) ? null : f;
    }

    /** A module was toggled in game: save and tell the launcher. */
    public static void moduleChanged(Modules.Module m) {
        PkConfig.save();
        if (sync != null) sync.moduleChanged(ModuleCatalog.toLauncherId(m.id), m.on(), System.currentTimeMillis());
    }

    /** HUD layout changed in the editor: save and tell the launcher. */
    public static void hudChanged() {
        PkConfig.save();
        if (sync == null) return;
        Map<String, float[]> pos = new LinkedHashMap<String, float[]>();
        Map<String, Boolean> on = new LinkedHashMap<String, Boolean>();
        for (String id : Hud.IDS) {
            PkConfig.Widget w = PkConfig.get().widget(id);
            pos.put(id, new float[]{w.x, w.y, w.scale});
            on.put(id, w.enabled);
        }
        sync.hudChanged(pos, on, System.currentTimeMillis());
    }
}
