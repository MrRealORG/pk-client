package gg.pk.client.mods;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GameOptions;
import net.minecraft.particle.ParticlesMode;

import java.util.Map;

/**
 * FPS Boost: one switch for lighter vanilla video settings (no clouds, no entity shadows, fewer particles, no biome
 * colour blending). Your previous values are remembered and come back when you turn it off. Only settings every
 * player already has in Video Settings; nothing here hides players or shows anything extra.
 */
public final class FpsBoost {
    private FpsBoost() {}

    public static void set(boolean on) {
        MinecraftClient mc = MinecraftClient.getInstance();
        PkConfig c = PkConfig.get();
        if (mc == null || mc.options == null) { c.fpsBoost = on; return; }
        GameOptions o = mc.options;
        Map<String, String> saved = c.fpsBoostSaved;
        if (on && !c.fpsBoost) {
            saved.clear();
            saved.put("clouds", o.getCloudRenderMode().getValue().name());
            saved.put("shadows", Boolean.toString(o.getEntityShadows().getValue()));
            saved.put("particles", o.getParticles().getValue().name());
            saved.put("biomeBlend", Integer.toString(o.getBiomeBlendRadius().getValue()));
            o.getCloudRenderMode().setValue(CloudRenderMode.OFF);
            o.getEntityShadows().setValue(false);
            o.getParticles().setValue(ParticlesMode.DECREASED);
            o.getBiomeBlendRadius().setValue(0);
        } else if (!on && c.fpsBoost) {
            try {
                if (saved.containsKey("clouds")) o.getCloudRenderMode().setValue(CloudRenderMode.valueOf(saved.get("clouds")));
                if (saved.containsKey("shadows")) o.getEntityShadows().setValue(Boolean.parseBoolean(saved.get("shadows")));
                if (saved.containsKey("particles")) o.getParticles().setValue(ParticlesMode.valueOf(saved.get("particles")));
                if (saved.containsKey("biomeBlend")) o.getBiomeBlendRadius().setValue(Integer.parseInt(saved.get("biomeBlend")));
            } catch (RuntimeException ignored) {
                // a hand-edited value: keep the current settings
            }
            saved.clear();
        }
        c.fpsBoost = on;
        o.write();
        if (mc.worldRenderer != null && mc.world != null) mc.worldRenderer.reload();   // biome blend needs a chunk rebuild
    }
}
