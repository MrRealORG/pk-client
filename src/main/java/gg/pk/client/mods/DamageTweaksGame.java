package gg.pk.client.mods;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;

/** Hurt cam: sets vanilla's own Damage Tilt option (Accessibility), so it works with every other mod. */
public final class DamageTweaksGame {
    private DamageTweaksGame() {}

    public static void applyTilt() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.options == null) return;
        PkConfig c = PkConfig.get();
        double want = c.damageTweaks ? DamageTweaks.tilt(c.hurtCam) : 1.0;
        var opt = mc.options.getDamageTiltStrength();
        if (Math.abs(opt.getValue() - want) > 1e-6) {
            opt.setValue(want);
            mc.options.write();
        }
    }
}
