package gg.pk.client.visual;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Motion blur by frame accumulation: one extra colour buffer keeps the last blurred frame, and every new world frame
 * is mixed with it ({@code new = frame * (1 - w) + history * w}). Costs one full-screen quad and one framebuffer blit
 * per frame, no extra world rendering. Runs right after the world is drawn, so the HUD, chat and menus stay sharp.
 * <p>
 * The weight is frame-rate independent: the slider is the trail you get at 60 FPS, and at 240 FPS each frame keeps
 * proportionally more of the history so the trail lasts the same time on screen. Off by default; Reduce motion turns
 * it off too. Any GL error turns it off for the session instead of breaking rendering.
 */
public final class MotionBlur {
    private static final Logger LOG = LoggerFactory.getLogger("PK Client");
    private static SimpleFramebuffer history;
    private static boolean fresh = true, failed;
    private static long lastFrame;
    private static Object lastWorld;

    private MotionBlur() {}

    public static boolean wanted() {
        PkConfig c = PkConfig.get();
        return c.motionBlur && !c.reduceMotion && !failed;
    }

    /** History weight for this frame. {@code strengthPct} 10..90 at 60 FPS; {@code dtMs} time since the last frame. */
    public static float weight(int strengthPct, double dtMs) {
        double s = Math.max(0.1, Math.min(0.9, strengthPct / 100.0));
        double dt = Math.max(1.0, Math.min(100.0, dtMs));
        double w = Math.pow(s, dt / (1000.0 / 60.0));
        return (float) Math.max(0.0, Math.min(0.95, w));
    }

    /** Called after the world is rendered, before the HUD. Never throws. */
    public static void apply(MinecraftClient client) {
        if (!wanted() || client.world == null) { release(); return; }
        try {
            Framebuffer main = client.getFramebuffer();
            int w = main.textureWidth, h = main.textureHeight;
            if (w <= 0 || h <= 0) return;
            if (history == null) {
                history = new SimpleFramebuffer(w, h, false);
                fresh = true;
            } else if (history.textureWidth != w || history.textureHeight != h) {
                history.resize(w, h);
                fresh = true;
            }
            if (client.world != lastWorld) { lastWorld = client.world; fresh = true; }
            long now = System.nanoTime();
            double dt = lastFrame == 0 ? 16.7 : (now - lastFrame) / 1_000_000.0;
            lastFrame = now;
            if (dt > 250) fresh = true;   // long stall (loading, alt-tab): don't smear an old picture in

            if (!fresh) {
                float a = weight(PkConfig.get().motionBlurStrength, dt);
                main.beginWrite(false);
                RenderSystem.enableBlend();
                RenderSystem.blendFunc(GL14.GL_CONSTANT_ALPHA, GL14.GL_ONE_MINUS_CONSTANT_ALPHA);
                GL14.glBlendColor(0f, 0f, 0f, a);
                history.drawInternal(w, h);
                GL14.glBlendColor(0f, 0f, 0f, 0f);
                RenderSystem.defaultBlendFunc();
                RenderSystem.disableBlend();
            }
            // history <- this (blurred) frame
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.fbo);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, history.fbo);
            GlStateManager._glBlitFrameBuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
            main.beginWrite(true);
            fresh = false;
        } catch (RuntimeException e) {
            failed = true;
            release();
            LOG.warn("PK Client motion blur failed; turned off for this session", e);
        }
    }

    /** Frees the history buffer (blur off, no world). The next frame starts clean. */
    public static void release() {
        if (history != null) {
            history.delete();
            history = null;
        }
        fresh = true;
        lastFrame = 0;
    }

    /** Lets motion blur try again (after a resource reload or the player turning it back on). */
    public static void resetFailure() { failed = false; }
}
