package gg.pk.client.visual;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import gg.pk.client.compat.ReplayCompat;
import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Motion blur by frame accumulation: one extra colour buffer keeps the last blurred frame, and every new world frame
 * is mixed with it ({@code new = frame * (1 - w) + history * w}). Costs one full-screen quad and one framebuffer blit
 * per frame, no extra world rendering.
 *
 * <p>Where it runs: right after the world is drawn and <b>before</b> the first-person hand (so your hand and held
 * item stay sharp unless "Blur hand" is on), and always before the HUD, chat and menus, so the hotbar, text and
 * screens never ghost.
 *
 * <p>When it restarts clean (no smear from an old picture): turning it on, resizing the window or changing GUI
 * scale (framebuffer size or object changed), joining or changing worlds and dimensions, teleports and respawns
 * (camera jumps more than 8 blocks in a frame), coming back from a menu, and any stall over 250 ms.
 *
 * <p>When it is off: by default (setting), with Reduce motion, while a menu is open (chat excluded; setting), in
 * ReplayMod replays (ReplayMod has its own export blur), and for the rest of the session after any GL error.
 *
 * <p>The weight is frame-rate independent: the slider is the trail you get at 60 FPS, and at 240 FPS each frame keeps
 * proportionally more of the history so the trail lasts the same time on screen.
 */
public final class MotionBlur {
    private static final Logger LOG = LoggerFactory.getLogger("PK Client");
    /** Never keep more than this much of the history, so trails always fade (no permanent ghost image). */
    public static final float MAX_WEIGHT = 0.92f;
    private static SimpleFramebuffer history;
    private static boolean fresh = true, failed;
    private static long lastFrame;
    private static Object lastWorld;
    private static int lastFbo = -1;
    private static Vec3d lastCam;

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
        return (float) Math.max(0.0, Math.min(MAX_WEIGHT, w));
    }

    /** True when the camera moved further than a normal frame could (teleport, respawn, dimension change). */
    public static boolean isCut(Vec3d before, Vec3d now) {
        return before == null || now == null || before.squaredDistanceTo(now) > 64.0;
    }

    /**
     * Called twice per frame by GameRendererMixin: after the world ({@code afterHand=false}) and after the hand
     * ({@code afterHand=true}); it blends at whichever point the "Blur hand" setting picks. Never throws.
     */
    public static void apply(MinecraftClient client, boolean afterHand) {
        if (afterHand != PkConfig.get().motionBlurHand) return;
        if (!wanted() || client.world == null || ReplayCompat.cameraFeaturesOff()) { release(); return; }
        if (client.currentScreen != null && !(client.currentScreen instanceof ChatScreen) && !PkConfig.get().motionBlurInMenus) {
            fresh = true;           // pause; restart clean when the menu closes
            lastFrame = 0;
            return;
        }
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
            if (main.fbo != lastFbo) { lastFbo = main.fbo; fresh = true; }
            if (client.world != lastWorld) { lastWorld = client.world; fresh = true; }
            Camera cam = client.gameRenderer.getCamera();
            Vec3d pos = cam == null ? null : cam.getPos();
            if (isCut(lastCam, pos)) fresh = true;
            lastCam = pos;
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
        lastCam = null;
        lastFbo = -1;
    }

    /** Lets motion blur try again (after a resource reload or the player turning it back on). */
    public static void resetFailure() { failed = false; }
}
