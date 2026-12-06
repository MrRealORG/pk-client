package gg.pk.client.visual;

import gg.pk.client.compat.ReplayCompat;
import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.DefaultFramebufferSet;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * PK menu blur: six Kawase passes at full resolution (4 bilinear taps each, ~24 texture reads per pixel in total),
 * a smooth Gaussian-like look for a fraction of the cost of a wide kernel. Strength is measured in pixels of a
 * 1080p screen and scaled to the real framebuffer height, so it looks the same at any window size or GUI scale.
 * Taps are clamped inside the image, so the edges never smear in colour from the opposite side (Minecraft's
 * framebuffers repeat by default, which made the vanilla blur bleed at the screen edges).
 * <p>
 * Blurs only what is already on screen (the world or the panorama); call it before drawing the menu. At most once
 * per frame: a second call in the same frame is ignored, so nested screens never double-blur.
 */
public final class PkBlur {
    private static final Logger LOG = LoggerFactory.getLogger("PK Client");
    public static final Identifier EFFECT = Identifier.of("pk-client", "menu_blur");
    private static boolean failed;
    private static long lastFrame = -1;

    private PkBlur() {}

    /** Kawase scale for a strength (0..20) and framebuffer height. Pure, unit-tested. */
    public static float scale(int strength, int framebufferHeight) {
        if (strength <= 0) return 0f;
        float s = Math.min(20, strength) / 8f;                 // 8 = the default look
        float res = Math.max(0.5f, Math.min(3f, framebufferHeight / 1080f));
        return Math.max(0.15f, Math.min(4f, s * res));
    }

    /** PK screens: blurs the picture behind the menu with the PK strength. Returns true when it blurred. */
    public static boolean behindMenu(DrawContext ctx) {
        return apply(ctx, PkConfig.get().menuBlur);
    }

    /** Blurs the main framebuffer now. {@code ctx} (may be null) is flushed first so queued drawing is included. */
    public static boolean apply(DrawContext ctx, int strength) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (failed || strength <= 0 || mc == null) return false;
        long frame = FrameStats.frameNumber();
        if (frame == lastFrame) return false;   // once per frame
        try {
            if (ctx != null) ctx.draw();
            Framebuffer main = mc.getFramebuffer();
            PostEffectProcessor fx = mc.getShaderLoader().loadPostEffect(EFFECT, DefaultFramebufferSet.MAIN_ONLY);
            if (fx == null) {
                failed = true;
                LOG.warn("PK Client blur could not load; menus use a plain dim for this session");
                return false;
            }
            fx.setUniforms("Scale", scale(strength, main.textureHeight));
            fx.render(main, mc.gameRenderer.pool);
            main.beginWrite(false);
            lastFrame = frame;
            return true;
        } catch (RuntimeException e) {
            failed = true;
            LOG.warn("PK Client blur failed; turned off for this session", e);
            return false;
        }
    }

    /** Vanilla menus (GameRenderer.renderBlur): PK blur at the vanilla Menu Background Blurriness (0..10). */
    public static boolean replaceVanilla(int vanillaBlurriness) {
        PkConfig c = PkConfig.get();
        if (!c.betterMenuBlur || failed) return false;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && ReplayCompat.isReplayScreen(mc.currentScreen)) return false;   // ReplayMod screens keep vanilla
        if (vanillaBlurriness <= 0) return true;   // player turned menu blur off: draw nothing, like vanilla
        return apply(null, Math.round(vanillaBlurriness * 1.6f)) || lastFrame == FrameStats.frameNumber();
    }

    public static void resetFailure() { failed = false; }
}
