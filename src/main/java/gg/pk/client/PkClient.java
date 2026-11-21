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
    private static PkBridge bridge;
    private static List<BridgeMessages.NewsItem> news = List.of();
    private static List<BridgeMessages.QuickJoin> launcherServers = List.of();
    private static Long coins;

    @Override
    public void onInitializeClient() {
        PkConfig.load(FabricLoader.getInstance().getConfigDir().resolve("pk-client.json"));

        gg.pk.client.mods.Zoom.key = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pk-client.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, "key.categories.pk-client"));
        hudEditorKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pk-client.hud_editor", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_CONTROL, "key.categories.pk-client"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.pk-client.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "key.categories.pk-client"));

        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((ctx, tick) -> gg.pk.client.hud.PkHud.render(ctx));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            gg.pk.client.hud.PkHud.tick(client);
            while (hudEditorKey.wasPressed()) {
                if (client.currentScreen == null && client.player != null) client.setScreen(new gg.pk.client.screen.HudEditorScreen(null));
            }
            while (menuKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new gg.pk.client.screen.PkModsScreen(null));
            }
        });

        // PK Menu button in the pause menu (top-left corner, clear of vanilla buttons)
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof GameMenuScreen menu && menu.shouldShowMenu()) {
                Screens.getButtons(screen).add(new PkButton(4, 4, 64, 16, "PK Menu", PkButton.Style.PRIMARY,
                        () -> client.setScreen(new gg.pk.client.screen.PkModsScreen(screen))).icon(gg.pk.client.ui.Icons.SETTINGS));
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
            public void reload(ResourceManager manager) { ColorFilterRenderer.resetFailure(); }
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
            }

            @Override
            public void onState(PkBridge.State state) {
                if (state != PkBridge.State.CONNECTED) { PkTheme.clearLauncherTokens(); coins = null; }
            }
        }, version(), mcVersion());
        bridge.start();
        gg.pk.client.install.Discover.init(version());
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> bridge.close());
        // Fabric turns PK Look on the first time it sees it, but only in memory. Save it to options.txt right away,
        // so a first session that closes without touching options does not lose the PK look on the next start.
        ClientLifecycleEvents.CLIENT_STARTED.register(c -> {
            String id = "pk-client:pk-look";
            if (c.getResourcePackManager().getEnabledIds().contains(id) && !c.options.resourcePacks.contains(id)) {
                c.options.resourcePacks.add(id);
                c.options.write();
            }
        });
        LOG.info("PK Client {} ready", version());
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
