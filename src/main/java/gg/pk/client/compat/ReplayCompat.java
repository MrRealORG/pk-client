package gg.pk.client.compat;

import gg.pk.client.config.PkConfig;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.entity.Entity;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * ReplayMod (Fabric, mod id {@code replaymod}) support, without a compile-time dependency on it.
 *
 * <p>What PK Client does while a replay is open (playback, path editing or video export):
 * <ul>
 *   <li>no PK HUD, waypoints, totem banners or keystrokes over the replay (they described the live game, not the
 *       recording) unless the player turns "HUD in replays" on;</li>
 *   <li>no motion blur (ReplayMod has its own for exports, and camera paths are not real time);</li>
 *   <li>no freelook (the replay camera is ReplayMod's own player entity);</li>
 *   <li>the vanilla pause menu is kept, because ReplayMod adds its "Exit replay" controls to it;</li>
 *   <li>nothing is drawn over ReplayMod's own screens (replay viewer, editor, render settings, export progress).</li>
 * </ul>
 * Every check is reflection-free on the hot path except one cached method call, and every failure just answers
 * "not in a replay", so a ReplayMod update can never crash PK Client.
 */
public final class ReplayCompat {
    private ReplayCompat() {}

    /** Mod id ReplayMod uses on Fabric. */
    public static final String MOD_ID = "replaymod";

    private static Boolean loaded;
    private static boolean reflectTried;
    private static Object replayModule;
    private static Method getReplayHandler;

    /** True when ReplayMod is installed. */
    public static boolean loaded() {
        if (loaded == null) {
            boolean l;
            try { l = FabricLoader.getInstance().isModLoaded(MOD_ID); } catch (RuntimeException | LinkageError e) { l = false; }
            loaded = l;
        }
        return loaded;
    }

    /** Test hook. */
    static void forceLoaded(Boolean value) { loaded = value; reflectTried = false; replayModule = null; getReplayHandler = null; }

    /**
     * True when the class name belongs to ReplayMod or to the jGui library it ships (also when relocated into
     * ReplayMod's own package). Pure string check, unit-tested.
     */
    public static boolean isReplayClassName(String name) {
        if (name == null) return false;
        return name.startsWith("com.replaymod.") || name.startsWith("de.johni0702.minecraft.gui.")
                || name.contains(".johni0702.minecraft.gui.");
    }

    /** True for ReplayMod's own screens (viewer, editor, render queue, export progress...). */
    public static boolean isReplayScreen(Screen screen) {
        return screen != null && loaded() && isReplayClassName(screen.getClass().getName());
    }

    /** True while a replay is open (watching, editing or exporting). */
    public static boolean inReplay() {
        if (!loaded()) return false;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return false;
        // 1) ReplayMod's camera is its own player entity class
        Entity cam = mc.getCameraEntity();
        if (cam != null && isReplayClassName(cam.getClass().getName())) return true;
        if (mc.player != null && isReplayClassName(mc.player.getClass().getName())) return true;
        // 2) ReplayModReplay.instance.getReplayHandler() != null
        Object handler = replayHandler();
        return handler != null;
    }

    private static Object replayHandler() {
        if (!reflectTried) {
            reflectTried = true;
            try {
                Class<?> c = Class.forName("com.replaymod.replay.ReplayModReplay");
                Field f = c.getField("instance");
                replayModule = f.get(null);
                getReplayHandler = c.getMethod("getReplayHandler");
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                replayModule = null;
                getReplayHandler = null;
            }
        }
        if (getReplayHandler == null) return null;
        try {
            if (replayModule == null) {
                replayModule = Class.forName("com.replaymod.replay.ReplayModReplay").getField("instance").get(null);
                if (replayModule == null) return null;
            }
            return getReplayHandler.invoke(replayModule);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            getReplayHandler = null;   // stop trying this session
            return null;
        }
    }

    /** PK overlays (HUD, waypoints, banners) step aside: ReplayMod screen open, or a replay with "HUD in replays" off. */
    public static boolean hideOverlays() {
        if (!loaded()) return false;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && isReplayScreen(mc.currentScreen)) return true;
        return inReplay() && !PkConfig.get().replayShowHud;
    }

    /** Gameplay-camera features (freelook, motion blur) are off in replays. */
    public static boolean cameraFeaturesOff() { return loaded() && inReplay(); }

    /**
     * Opens ReplayMod's replay viewer (the button ReplayMod adds to the vanilla title screen, which the PK lobby
     * replaces). Returns false when it could not be opened; the caller then falls back to the classic title screen.
     */
    public static boolean openReplayViewer() {
        if (!loaded()) return false;
        try {
            Class<?> mod = Class.forName("com.replaymod.replay.ReplayModReplay");
            Object inst = mod.getField("instance").get(null);
            Class<?> viewer = Class.forName("com.replaymod.replay.gui.screen.GuiReplayViewer");
            Object screen = viewer.getConstructor(mod).newInstance(inst);
            viewer.getMethod("display").invoke(screen);
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            org.slf4j.LoggerFactory.getLogger("PK Client").info("ReplayMod viewer could not be opened directly ({}); using the classic title screen", e.toString());
            return false;
        }
    }
}
