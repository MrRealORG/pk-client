package gg.pk.client.menu;

import gg.pk.client.config.PkConfig;
import gg.pk.client.link.PkLink;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;

import java.util.List;

/**
 * Developer screenshot run, OFF unless the JVM is started with {@code -Dpk.devshots=1} (used headless under xvfb
 * to check the UI: first launch, title, PK Menu, settings panel, HUD, HUD editor). It walks the screens, saves
 * PNGs to {@code run/screenshots/pk-*.png}, then quits. The party shown in the HUD shot is SAMPLE data installed
 * only in this mode, so the party element can be seen without a launcher. Never active for players.
 */
public final class DevShots {
    private static int tick, step;
    private static long stepAt;

    private DevShots() {}

    public static boolean enabled() { return System.getProperty("pk.devshots") != null; }

    static void init() {
        if (!enabled()) return;
        ClientTickEvents.END_CLIENT_TICK.register(DevShots::tick);
    }

    private static void shot(MinecraftClient mc, String name) {
        ScreenshotRecorder.saveScreenshot(mc.runDirectory, "pk-" + name + ".png", mc.getFramebuffer(), t -> {});
    }

    private static boolean waited(int ticks) { return tick - stepAt >= ticks; }

    private static void next() { step++; stepAt = tick; }

    private static void tick(MinecraftClient mc) {
        tick++;
        if (mc.getOverlay() != null) { stepAt = tick; return; }   // still loading
        switch (step) {
            case 0 -> { if (waited(60)) { shot(mc, "first-launch"); next(); } }
            case 1 -> {
                PkConfig.get().firstLaunchDone = true;
                mc.setScreen(new net.minecraft.client.gui.screen.TitleScreen());
                next();
            }
            case 2 -> { if (waited(60)) { shot(mc, "title"); mc.setScreen(new PkMenuOverlay(mc.currentScreen)); next(); } }
            case 3 -> { if (waited(30)) { shot(mc, "menu"); next(); } }
            case 4 -> {
                if (mc.currentScreen instanceof PkMenuOverlay o) o.devOpenSettings("crosshair");
                next();
            }
            case 5 -> { if (waited(10)) { shot(mc, "menu-settings"); step = 20; stepAt = tick; } }
            // r3: PK Settings list, then a row with its settings open
            case 20 -> { mc.setScreen(new gg.pk.client.screen.PkSettingsScreen(null)); next(); }
            case 21 -> { if (waited(20)) { shot(mc, "settings-list"); if (mc.currentScreen instanceof gg.pk.client.screen.PkSettingsScreen s) s.devExpand("crosshair"); next(); } }
            case 22 -> { if (waited(20)) { shot(mc, "settings-open"); if (mc.currentScreen instanceof gg.pk.client.screen.PkSettingsScreen s) { s.devCategory(ModuleRegistry.Category.UTILITY); } next(); } }
            case 23 -> { if (waited(10) && mc.currentScreen instanceof gg.pk.client.screen.PkSettingsScreen s) { s.devExpand("dynamicfps"); next(); } }
            case 24 -> { if (waited(20)) { shot(mc, "settings-dynamicfps"); step = 6; stepAt = tick; } }
            case 6 -> {
                PkLink.setPartySource(() -> List.of(
                        new PkLink.PartyMember("Ahmad", true, true, false),
                        new PkLink.PartyMember("Rohxama", false, false, false),
                        new PkLink.PartyMember("Zain", false, false, true)));
                gg.pk.client.hud.HudPresets.apply(gg.pk.client.hud.HudPresets.PVP);
                PkConfig c = PkConfig.get();
                c.hudCoords = true; c.hudCompass = true; c.crosshairCustom = true;
                c.hudSession = true; c.hudSprint = true;
                mc.setScreen(null);
                var info = new net.minecraft.world.level.LevelInfo("pkshots", net.minecraft.world.GameMode.CREATIVE, false,
                        net.minecraft.world.Difficulty.PEACEFUL, true,
                        new net.minecraft.world.GameRules(net.minecraft.resource.DataConfiguration.SAFE_MODE.enabledFeatures()),
                        net.minecraft.resource.DataConfiguration.SAFE_MODE);
                mc.createIntegratedServerLoader().createAndStart("pkshots-" + System.currentTimeMillis(), info,
                        new net.minecraft.world.gen.GeneratorOptions(4242L, false, false),
                        net.minecraft.world.gen.WorldPresets::createDemoOptions, new net.minecraft.client.gui.screen.TitleScreen());
                next();
            }
            case 7 -> { if (mc.world != null && mc.player != null && mc.currentScreen == null && waited(20)) { gg.pk.client.mods.DurabilityAlert.preview("Diamond Pickaxe is at 9% durability"); next(); } else if (waited(2400)) step = 99; }
            case 8 -> { if (waited(100)) { shot(mc, "hud"); mc.setScreen(new gg.pk.client.screen.HudEditorScreen(null)); next(); } }
            case 9 -> { if (waited(30)) { shot(mc, "hud-editor"); mc.setScreen(new PkMenuOverlay(null)); next(); } }
            case 10 -> { if (waited(30)) { shot(mc, "menu-ingame"); mc.setScreen(new PartyScreen(null)); next(); } }
            case 11 -> { if (waited(20)) { shot(mc, "party"); step = 99; stepAt = tick; } }
            case 99 -> { if (waited(20)) mc.scheduleStop(); }
            default -> {}
        }
    }
}
