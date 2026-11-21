package gg.pk.client.visual;

import gg.pk.client.config.ColorFilter;
import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.client.util.ObjectAllocator;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Applies the player's colour filter to the world image, before the HUD and menus are drawn. */
public final class ColorFilterRenderer {
    private static final Logger LOG = LoggerFactory.getLogger("PK Client");
    public static final Identifier EFFECT = Identifier.of("pk-client", "color_filter");
    private static boolean failed;

    private ColorFilterRenderer() {}

    /** True when the current settings change the picture at all. */
    public static boolean isActive() {
        PkConfig c = PkConfig.get();
        return !"none".equals(c.colorFilter) || c.filterSaturation != 100 || c.filterContrast != 100 || c.filterBrightness != 100;
    }

    /** Called right after the world is rendered. Never throws: a broken shader just turns the filter off. */
    public static void apply(MinecraftClient client, ObjectAllocator pool) {
        if (failed || client.world == null || !isActive()) return;
        try {
            PostEffectProcessor fx = client.getShaderLoader().loadPostEffect(EFFECT, DefaultFramebufferSet.MAIN_ONLY);
            if (fx == null) {
                failed = true;
                LOG.warn("PK Client colour filter could not load; colour filters are turned off for this session");
                return;
            }
            PkConfig c = PkConfig.get();
            float[] m = ColorFilter.byId(c.colorFilter).matrix;
            for (int i = 0; i < 9; i++) fx.setUniforms("M" + i, m[i]);
            fx.setUniforms("Saturation", c.filterSaturation / 100f);
            fx.setUniforms("Contrast", c.filterContrast / 100f);
            fx.setUniforms("Brightness", c.filterBrightness / 100f);
            fx.render(client.getFramebuffer(), pool);
            client.getFramebuffer().beginWrite(false);
        } catch (RuntimeException e) {
            failed = true;
            LOG.warn("PK Client colour filter failed; turned off for this session", e);
        }
    }

    /** Lets the filter try again after a resource reload. */
    public static void resetFailure() { failed = false; }
}
