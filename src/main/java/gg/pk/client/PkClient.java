package gg.pk.client;

import gg.pk.client.bridge.BridgeMessages;
import gg.pk.client.bridge.PkBridge;
import gg.pk.client.config.PkConfig;
import gg.pk.client.screen.PkMenuScreen;
import gg.pk.client.theme.PkTheme;
import gg.pk.client.ui.PkButton;
import gg.pk.client.visual.ColorFilterRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public final class PkClient implements ClientModInitializer {
    public static final String MOD_ID = "pk-client";
    public static final Logger LOG = LoggerFactory.getLogger("PK Client");

    public static KeyBinding menuKey;
    public static KeyBinding hudEditorKey;
    public static KeyBinding waypointsKey;
    public static KeyBinding waypointAddKey;
    public static KeyBinding emoteKey;
    public static KeyBinding clipKey;
    public static KeyBinding shareKey;
    public static KeyBinding coordsKey;
    public static KeyBinding settingsKey;
    private static PkBridge bridge;
    private static List<BridgeMessages.NewsItem> news = List.of();
    private static List<BridgeMessages.QuickJoin> launcherServers = List.of();
    private static Long coins;
    // Launcher bridge data (protocol 1). OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
    private static BridgeMessages.Profile profile;
    private static List<BridgeMessages.Account> accounts = List.of();
    private static String skinStatus;
    private static String accountStatus;
    private static boolean relaunchNeeded;
    private static String pendingSkinId;
    private static java.util.function.Consumer<String> pendingSkinDone;
    private static String pendingSwitchId;
    private static int bridgeRevision;
    private static int statusTicks;

    @Override
    public void onInitializeClient() {
        PkConfig.load(FabricLoader.getInstance().getConfigDir().resolve("pk-client.json"));

        gg.pk.client.mods.Zoom.key = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pk-client.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, "key.categories.pk-client"));
        gg.pk.client.mods.Freelook.key = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pk-client.freelook", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, "key.categories.pk-client"));
        waypointsKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pk-client.waypoints", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, "key.categories.pk-client"));
        waypointAddKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pk-client.waypoint_add", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "key.categories.pk-client"));
        gg.pk.client.mods.Waypoints.load(FabricLoader.getInstance().getConfigDir().resolve("pk-client-waypoints.json"));
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_TRANSLUCENT.register(gg.pk.client.mods.WaypointRender::renderWorld);
        hudEditorKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pk-client.hud_editor", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_CONTROL, "key.categories.pk-client"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pk-client.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "key.categories.pk-client"));
        // v4: emote wheel and quick replay clip
        emoteKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pk-client.emotes", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.pk-client"));
        clipKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pk-client.clip", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_F8, "key.categories.pk-client"));
        // client r3: screenshot share, coordinate share, settings list (unbound by default, so nothing clashes)
        shareKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pk-client.share", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "key.categories.pk-client"));
        coordsKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pk-client.coords", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "key.categories.pk-client"));
        settingsKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pk-client.settings", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "key.categories.pk-client"));

        // Combo and reach (display only): measured when you hit something.
        net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player, world, hand, target, hit) -> {
            if (world.isClient && player == net.minecraft.client.MinecraftClient.getInstance().player && target.isAttackable()) {
                net.minecraft.util.math.Vec3d eye = player.getEyePos();
                net.minecraft.util.math.Box b = target.getBoundingBox();
                double cx = net.minecraft.util.math.MathHelper.clamp(eye.x, b.minX, b.maxX);
                double cy = net.minecraft.util.math.MathHelper.clamp(eye.y, b.minY, b.maxY);
                double cz = net.minecraft.util.math.MathHelper.clamp(eye.z, b.minZ, b.maxZ);
                gg.pk.client.hud.Combat.onHit(System.currentTimeMillis(), eye.distanceTo(new net.minecraft.util.math.Vec3d(cx, cy, cz)));
            }
            return net.minecraft.util.ActionResult.PASS;
        });
        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((ctx, tick) -> {
            gg.pk.client.mods.WaypointRender.renderHud(ctx);
            gg.pk.client.hud.PkHud.render(ctx);
            gg.pk.client.minimap.Minimap.render(ctx);
            gg.pk.client.mods.DurabilityAlert.render(ctx);
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            gg.pk.client.mods.Totems.tick(client);
            gg.pk.client.ui.Pixel.applyMode(PkConfig.get().lightMode);
            gg.pk.client.hud.PkHud.tick(client);
            PkConfig.flush(false);
            gg.pk.client.mods.WaypointRender.tick(client);
            gg.pk.client.emotes.EmoteState.tick(client);
            gg.pk.client.oldanim.OldAnim.tick(client);
            gg.pk.client.minimap.Minimap.tick(client);
            gg.pk.client.perf.DynamicFps.tick(client);
            gg.pk.client.mods.DurabilityAlert.tick(client);
            gg.pk.client.hud.SessionClock.tick(sessionKey(client), System.currentTimeMillis());
            while (shareKey.wasPressed()) gg.pk.client.share.ScreenshotShare.shareLast();
            while (coordsKey.wasPressed()) { if (client.currentScreen == null) gg.pk.client.mods.CoordShare.press(client); }
            while (settingsKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new gg.pk.client.screen.PkSettingsScreen(null));
            }
            while (emoteKey.wasPressed()) {
                if (client.currentScreen == null && client.player != null) client.setScreen(new gg.pk.client.screen.EmoteWheelScreen(emoteKey));
            }
            while (clipKey.wasPressed()) gg.pk.client.clip.QuickClip.press();
            while (waypointsKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new gg.pk.client.screen.WaypointsScreen(null));
            }
            while (waypointAddKey.wasPressed()) {
                if (client.currentScreen == null) {
                    var w = gg.pk.client.mods.WaypointRender.addHere(null);
                    client.inGameHud.setOverlayMessage(net.minecraft.text.Text.literal(w != null ? "Waypoint added: " + w.name : "Couldn't add a waypoint here"), false);
                }
            }
            if (client.player != null) gg.pk.client.hud.Combat.tickHurt(client.player.hurtTime);
            while (hudEditorKey.wasPressed()) {
                if (client.currentScreen == null && client.player != null) client.setScreen(new gg.pk.client.screen.HudEditorScreen(null));
            }
            while (menuKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen("settings".equals(PkConfig.get().menuOpens)
                        ? new gg.pk.client.screen.PkSettingsScreen(null) : new gg.pk.client.menu.PkMenuOverlay(null));
            }
            // Tell PK Launcher where the player is (server, real FPS) every 10 s while connected.
            if (++statusTicks >= 200) {
                statusTicks = 0;
                if (bridge != null && bridge.isConnected()) {
                    var entry = client.getCurrentServerEntry();
                    String server = client.world == null ? null : client.isInSingleplayer() ? "Singleplayer" : entry != null ? entry.address : null;
                    var self = client.player == null || client.getNetworkHandler() == null ? null
                            : client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
                    String screen = client.world == null ? "menu" : "world";
                    bridge.sendGameStatus(server, client.getCurrentFps(), screen, self == null || client.isInSingleplayer() ? -1 : self.getLatency());
                }
            }
        });

        // PK Menu button in the pause menu (top-left corner, clear of vanilla buttons)
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof GameMenuScreen menu && menu.shouldShowMenu() && !gg.pk.client.compat.ReplayCompat.inReplay()) {
                Screens.getButtons(screen).add(new PkButton(4, 4, 64, 16, "PK Menu", PkButton.Style.PRIMARY,
                        () -> client.setScreen(new gg.pk.client.menu.PkMenuOverlay(screen))).icon(gg.pk.client.ui.Icons.SETTINGS));
            }
        });

        // PK Look: every vanilla menu in PK style. A normal resource pack, on by default, can be turned off in Resource Packs.
        FabricLoader.getInstance().getModContainer(MOD_ID).ifPresent(mod -> ResourceManagerHelper.registerBuiltinResourcePack(
                Identifier.of(MOD_ID, "pk-look"), mod, net.minecraft.text.Text.literal("PK Look"),
                net.fabricmc.fabric.api.resource.ResourcePackActivationType.DEFAULT_ENABLED));

        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public Identifier getFabricId() { return Identifier.of(MOD_ID, "reload"); }

            @Override
            public void reload(ResourceManager manager) { ColorFilterRenderer.resetFailure(); gg.pk.client.visual.MotionBlur.resetFailure(); gg.pk.client.visual.PkBlur.resetFailure(); }
        });

        bridge = new PkBridge(MinecraftClient.getInstance()::execute, new PkBridge.Listener() {
            @Override
            public void onTheme(BridgeMessages.Theme t) {
                PkTheme.applyLauncherTokens(t.accent(), t.background(), t.panel(), t.text(), t.muted());
                if (t.reduceMotion() != null && PkConfig.get().syncThemeWithLauncher) {
                    PkConfig.get().reduceMotion = t.reduceMotion();
                }
            }

            @Override
            public void onNews(List<BridgeMessages.NewsItem> items) { news = List.copyOf(items); }

            @Override
            public void onQuickJoin(List<BridgeMessages.QuickJoin> servers) { launcherServers = List.copyOf(servers); }

            @Override
            public void onCoins(long balance) { coins = balance; }

            @Override
            public void onSkin(BridgeMessages.Skin skin) {
                gg.pk.client.ui.SkinView.setLauncherSkin(skin.png(), skin.slim(), skin.name());
                bridgeRevision++;
            }

            @Override
            public void onState(PkBridge.State state) {
                gg.pk.client.pk.PkSocial.onBridgeState(state);
                if (state != PkBridge.State.CONNECTED) {
                    PkTheme.clearLauncherTokens();
                    coins = null;
                    accounts = List.of();
                    if (pendingSkinId != null) { pendingSkinId = null; skinStatus = "PK Launcher closed before the skin changed."; finishSkin(skinStatus); }
                    if (pendingSwitchId != null) { pendingSwitchId = null; accountStatus = "PK Launcher closed before switching."; }
                }
                bridgeRevision++;
            }

            @Override
            public void onHello(BridgeMessages.HelloOk hello) {
                LOG.info("PK Launcher {} connected (bridge protocol {})", hello.launcherVersion(), hello.protocol());
                bridgeRevision++;
            }

            @Override
            public void onProfile(BridgeMessages.Profile p) { profile = p; bridgeRevision++; }

            @Override
            public void onAccounts(List<BridgeMessages.Account> list) { accounts = List.copyOf(list); bridgeRevision++; }

            @Override
            public void onSkinApplied(BridgeMessages.Result r) {
                if (r.id() != null && !r.id().equals(pendingSkinId)) return;
                pendingSkinId = null;
                skinStatus = r.message();
                if (r.ok()) bridge.requestProfile();
                finishSkin(r.ok() ? null : r.message());
                bridgeRevision++;
            }

            @Override
            public void onAccountSwitched(BridgeMessages.Result r) {
                if (r.id() != null && !r.id().equals(pendingSwitchId)) return;
                pendingSwitchId = null;
                accountStatus = r.message();
                relaunchNeeded = r.ok() && r.relaunchRequired();
                bridgeRevision++;
            }

            @Override
            public void onError(BridgeMessages.ErrorMsg e) {
                gg.pk.client.pk.PkSocial.onError(e);
                if (e.id() != null && e.id().equals(pendingSkinId)) { pendingSkinId = null; skinStatus = e.message(); finishSkin(e.message()); }
                else if (e.id() != null && e.id().equals(pendingSwitchId)) { pendingSwitchId = null; accountStatus = e.message(); }
                else if ("skin.apply".equals(e.forType())) { pendingSkinId = null; skinStatus = e.message(); finishSkin(e.message()); }
                bridgeRevision++;
            }

            // Bridge protocol 2: PK identity, PK players, settings sync (gg.pk.client.pk).
            @Override
            public void onPkProfile(BridgeMessages.PkProfile p) { gg.pk.client.pk.PkSocial.onPkProfile(p); bridgeRevision++; }

            @Override
            public void onSkinChanged(BridgeMessages.Skin skin) { gg.pk.client.pk.PkSocial.onSkinChanged(skin); }

            @Override
            public void onPkPlayers(BridgeMessages.PkPlayers players) { gg.pk.client.pk.PkSocial.onPkPlayers(players); }

            @Override
            public void onClientSettings(com.google.gson.JsonObject settings) { gg.pk.client.pk.PkSocial.onClientSettings(settings); bridgeRevision++; }
        }, version(), mcVersion());
        gg.pk.client.pk.PkSocial.init(bridge);
        gg.pk.client.cosmetics.CosmeticState.init();
        gg.pk.client.emotes.EmoteState.init();   // v4: emotes shared through the launcher (feature "emotes")
        gg.pk.client.clip.QuickClip.init();      // v4: Studio clip hotkey (feature "studio.clip")
        gg.pk.client.minimap.Minimap.init();     // v4: mini-map + server "no mini-map" signals
        gg.pk.client.share.ScreenshotShare.init();   // r3: screenshot share (feature "screenshot.share")
        gg.pk.client.net.Reconnect.init();           // r3: reconnect button / auto reconnect
        registerCommands();
        // PK cosmetics: one feature layer on every player renderer (look only, see cosmetics/CosmeticRenderer)
        net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, ctx) -> {
            if (renderer instanceof net.minecraft.client.render.entity.PlayerEntityRenderer pr)
                helper.register(new gg.pk.client.cosmetics.CosmeticRenderer(pr));
        });
        bridge.start();
        gg.pk.client.install.Discover.init(version());
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> { PkConfig.flush(true); bridge.close(); });
        // Fabric turns PK Look on the first time it sees it, but only in memory. Save it to options.txt right away,
        // so a first session that closes without touching options does not lose the PK look on the next start.
        ClientLifecycleEvents.CLIENT_STARTED.register(c -> {
            String id = "pk-client:pk-look";
            if (c.getResourcePackManager().getEnabledIds().contains(id) && !c.options.resourcePacks.contains(id)) {
                c.options.resourcePacks.add(id);
                c.options.write();
            }
        });
        gg.pk.client.menu.MenuInit.init();   // PK Menu v2: menu, modules, first launch (feat/menu-v2)
        LOG.info("PK Client {} ready", version());
    }

    /** Client-only commands (never sent to the server): /pkshare, /pkcoords, /pksettings. */
    private static void registerCommands() {
        net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> {
            dispatcher.register(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("pkshare").executes(ctx -> {
                MinecraftClient.getInstance().send(gg.pk.client.share.ScreenshotShare::shareLast);
                return 1;
            }));
            dispatcher.register(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("pkcoords").executes(ctx -> {
                MinecraftClient mc = MinecraftClient.getInstance();
                mc.send(() -> gg.pk.client.mods.CoordShare.press(mc, "clipboard"));
                return 1;
            }));
            dispatcher.register(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("pksettings").executes(ctx -> {
                MinecraftClient mc = MinecraftClient.getInstance();
                mc.send(() -> mc.setScreen(new gg.pk.client.screen.PkSettingsScreen(null)));
                return 1;
            }));
        });
    }

    /** Key for the Session HUD timer: the server address or the singleplayer world, null in menus. */
    private static String sessionKey(MinecraftClient mc) {
        if (mc.world == null || mc.player == null) return null;
        if (mc.isInSingleplayer() && mc.getServer() != null) return "sp:" + mc.getServer().getSaveProperties().getLevelName();
        var e = mc.getCurrentServerEntry();
        return e != null ? "mp:" + e.address : "world";
    }

    public static PkBridge bridge() { return bridge; }

    public static boolean launcherConnected() { return bridge != null && bridge.isConnected(); }

    public static List<BridgeMessages.NewsItem> news() { return news; }

    /** PK Coins from the launcher, or null when unknown. Never invented. */
    public static Long coins() { return coins; }

    public static String coinsText() {
        return coins == null ? "PK Coins" : String.format(java.util.Locale.ROOT, "%,d", coins);
    }

    public static List<BridgeMessages.QuickJoin> launcherServers() { return launcherServers; }

    // ---- skin and account changer (through PK Launcher) ----

    /** Player profile from PK Launcher (name, UUID, skin URL, cape), or null. Never contains tokens. */
    public static BridgeMessages.Profile profile() { return profile; }

    public static List<BridgeMessages.Account> accounts() { return accounts; }

    /** Plain-words status of the last skin change, or null. */
    public static String skinStatus() { return skinStatus; }

    public static String accountStatus() { return accountStatus; }

    public static boolean skinChangePending() { return pendingSkinId != null; }

    public static boolean accountSwitchPending() { return pendingSwitchId != null; }

    /** True after a switch: the launcher has the new account; the game needs a restart to use it. */
    public static boolean relaunchNeeded() { return relaunchNeeded; }

    /** Changes every time bridge data changes, so open screens know to redraw. */
    public static int bridgeRevision() { return bridgeRevision; }

    /**
     * Sends a skin to PK Launcher, which applies it through the official Minecraft Services API. Game thread.
     * {@code done} gets null on success, else plain words why not (also called on the game thread).
     */
    public static void applySkin(byte[] png, boolean slim, java.util.function.Consumer<String> done) {
        String problem = BridgeMessages.checkSkinPng(png);
        if (problem == null && (bridge == null || !bridge.hasFeature("skin.apply"))) problem = "Open PK Launcher to use this.";
        if (problem == null && pendingSkinId != null) problem = "A skin change is already on its way.";
        if (problem != null) { skinStatus = problem; bridgeRevision++; done.accept(problem); return; }
        pendingSkinId = bridge.applySkin(png, slim);
        if (pendingSkinId == null) {
            skinStatus = "Couldn't send the skin to PK Launcher.";
            bridgeRevision++;
            done.accept(skinStatus);
            return;
        }
        pendingSkinDone = done;
        skinStatus = "Changing your skin\u2026";
        bridgeRevision++;
    }

    private static void finishSkin(String error) {
        java.util.function.Consumer<String> d = pendingSkinDone;
        pendingSkinDone = null;
        if (d != null) d.accept(error);
    }

    /** Asks PK Launcher to make another saved account active (takes effect after a restart). Game thread. */
    public static void switchAccount(String uuid) {
        if (bridge == null || !bridge.hasFeature("account.switch")) {
            accountStatus = "Open PK Launcher to use this.";
            bridgeRevision++;
            return;
        }
        pendingSwitchId = bridge.switchAccount(uuid);
        accountStatus = pendingSwitchId != null ? "Switching in PK Launcher\u2026" : "That account wasn't found.";
        bridgeRevision++;
    }

    public static String version() {
        return FabricLoader.getInstance().getModContainer(MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("dev")
                .replaceFirst("-mc.*$", "");
    }

    public static String mcVersion() { return SharedConstants.getGameVersion().getName(); }

    public static String loaderVersion() {
        return FabricLoader.getInstance().getModContainer("fabricloader")
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?");
    }
}
