package gg.pk.legacy.screen;

import net.minecraft.client.MinecraftClient;

/** Openers for the editors, used by module settings rows. Each returns to the screen that was open. */
public final class Screens {
    private Screens() {}

    private static MinecraftClient mc() { return MinecraftClient.getInstance(); }

    public static final Runnable HUD_EDITOR = new Runnable() { public void run() { mc().setScreen(new HudEditorScreen(mc().currentScreen)); } };
    public static final Runnable CROSSHAIR = new Runnable() { public void run() { mc().setScreen(new CrosshairScreen(mc().currentScreen)); } };
    public static final Runnable WAYPOINTS = new Runnable() { public void run() { mc().setScreen(new WaypointsScreen(mc().currentScreen)); } };
    public static final Runnable SKINS = new Runnable() { public void run() { mc().setScreen(new SkinsScreen(mc().currentScreen)); } };
    public static final Runnable ACCOUNTS = new Runnable() { public void run() { mc().setScreen(new AccountsScreen(mc().currentScreen)); } };
}
