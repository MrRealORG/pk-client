package gg.pk.client.mods;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.math.MathHelper;

/** Hold the freelook key (Left Alt) to look around without turning your player. Camera only, no gameplay effect. */
public final class Freelook {
    public static KeyBinding key;
    private static boolean on;
    private static float yaw, pitch;

    private Freelook() {}

    /** Pure rule: freelook may run when enabled, and on servers only when the user allows it. */
    public static boolean allowed(boolean enabled, boolean multiplayer, boolean allowOnServers) {
        return enabled && (!multiplayer || allowOnServers);
    }

    public static boolean active() {
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean want = key != null && key.isPressed() && mc.currentScreen == null && mc.player != null
                && !gg.pk.client.compat.ReplayCompat.cameraFeaturesOff()
                && allowed(PkConfig.get().freelook, !mc.isInSingleplayer(), PkConfig.get().freelookServers);
        if (want && !on) { yaw = mc.player.getYaw(); pitch = mc.player.getPitch(); }
        on = want;
        return on;
    }

    public static void turn(double dx, double dy) {
        yaw += (float) dx * 0.15f;
        pitch = MathHelper.clamp(pitch + (float) dy * 0.15f, -90f, 90f);
    }

    public static float yaw() { return yaw; }
    public static float pitch() { return pitch; }
}
