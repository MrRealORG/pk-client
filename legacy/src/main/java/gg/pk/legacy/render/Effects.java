package gg.pk.legacy.render;

import com.mojang.blaze3d.platform.GLX;
import com.mojang.blaze3d.platform.GlStateManager;
import gg.pk.legacy.config.PkConfig;
import gg.pk.legacy.screen.PkScreen;
import gg.pk.legacy.util.Anim;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.PostProcessShader;
import net.minecraft.client.gl.ShaderEffect;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;

import java.util.List;

/**
 * Menu blur and motion blur for 1.8.9.
 *
 * <p>Menu blur: PK's own two-pass post shader (assets/minecraft/shaders/program/pk_blur.*, triangle-weighted taps,
 * clamped inside the frame so edges don't bleed) run on our own ShaderEffect, not the game's single shader slot, so
 * it never fights spectator/super-secret shaders. Strength eases in over ~180 ms. When shaders are unsupported or the
 * shader fails to load, the cheap fallback is a plain dim (the screen's own background).
 *
 * <p>Motion blur (off by default): keeps the previous frame in a framebuffer and lays it over the new one at the
 * chosen strength, after the world and before the HUD, so the hotbar and menus never ghost. Restarts on resize and
 * pauses while a menu is open.
 */
public final class Effects {
    private Effects() {}

    private static final Identifier BLUR = new Identifier("pk-client", "shaders/post/menu_blur.json");
    private static ShaderEffect blur;
    private static boolean blurBroken;
    private static int blurW, blurH;
    private static final Anim.Fade blurFade = new Anim.Fade();

    /** Should the current screen get the PK blur behind it? */
    public static boolean wantsBlur(Screen s) {
        PkConfig c = PkConfig.get();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!c.menuBlur || s == null || mc.world == null || s instanceof ChatScreen) return false;
        if (s instanceof gg.pk.legacy.screen.HudEditorScreen) return false;   // you need to see the world while placing the HUD
        return s instanceof PkScreen || c.menuBlurEverywhere;
    }

    /** True when the blur is drawn (screens use this to pick a lighter dim). */
    public static boolean blurActive() { return blur != null && !blurBroken && blurFade.value() > 0.01f; }

    /** Called right before the current screen renders (GameRenderer.render). */
    public static void renderMenuBlur(float tickDelta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        float v = blurFade.update(wantsBlur(mc.currentScreen), PkConfig.get().reduceMotion ? 0 : 180);
        if (v <= 0.01f || blurBroken || !GLX.shadersSupported) return;
        try {
            Framebuffer main = mc.getFramebuffer();
            if (blur == null) {
                blur = new ShaderEffect(mc.getTextureManager(), mc.getResourceManager(), main, BLUR);
                blurW = -1;
            }
            if (blurW != mc.width || blurH != mc.height) {
                blur.setupDimensions(mc.width, mc.height);
                blurW = mc.width; blurH = mc.height;
            }
            float radius = Math.max(1f, PkConfig.get().menuBlurStrength * Anim.easeOut(v) * (mc.height / 1080f) * 1.6f);
            List<PostProcessShader> passes = ((ShaderEffectAccess) blur).pk$passes();
            for (PostProcessShader p : passes) {
                GlUniform u = p.getProgram().getUniformByName("Radius");
                if (u != null) u.set(radius);
            }
            GlStateManager.matrixMode(GL11.GL_TEXTURE);
            GlStateManager.pushMatrix();
            GlStateManager.loadIdentity();
            blur.render(tickDelta);
            GlStateManager.popMatrix();
            mc.getFramebuffer().bind(true);
            mc.gameRenderer.setupHudMatrixMode();
        } catch (Throwable t) {
            blurBroken = true;   // fall back to the plain dim for this session
            if (blur != null) try { blur.disable(); } catch (Throwable ignored) { }
            blur = null;
            mc.getFramebuffer().bind(true);
            mc.gameRenderer.setupHudMatrixMode();
        }
    }

    /** Accessor implemented by a mixin on ShaderEffect. */
    public interface ShaderEffectAccess {
        List<PostProcessShader> pk$passes();
    }

    // ------------------------------------------------------------------ motion blur

    private static Framebuffer history;
    private static boolean historyValid;

    /** Called after the world (and vanilla shaders) are drawn, before the HUD. */
    public static void renderMotionBlur() {
        MinecraftClient mc = MinecraftClient.getInstance();
        PkConfig c = PkConfig.get();
        boolean on = c.motionBlur && !c.reduceMotion && mc.world != null && GLX.supportsFbo() && mc.options.fbo
                && (mc.currentScreen == null || mc.currentScreen instanceof ChatScreen);
        if (!on) { historyValid = false; return; }
        Framebuffer main = mc.getFramebuffer();
        int w = main.textureWidth, h = main.textureHeight;
        try {
            if (history == null) history = new Framebuffer(w, h, false);
            if (history.textureWidth != w || history.textureHeight != h) { history.resize(w, h); historyValid = false; }
            if (historyValid) {
                float a = Math.max(0.1f, Math.min(0.9f, c.motionBlurStrength / 100f)) * 0.92f;
                main.bind(false);
                drawTexture(history.colorAttachment, mc.width, mc.height, a);
            }
            history.bind(false);
            drawTexture(main.colorAttachment, mc.width, mc.height, 1f);
            historyValid = true;
        } finally {
            main.bind(true);
            mc.gameRenderer.setupHudMatrixMode();
        }
    }

    /** Full-viewport textured quad with alpha (ortho in pixels). */
    private static void drawTexture(int tex, int w, int h, float alpha) {
        GlStateManager.viewport(0, 0, w, h);
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.loadIdentity();
        GlStateManager.ortho(0, w, h, 0, 1000, 3000);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.loadIdentity();
        GlStateManager.translate(0f, 0f, -2000f);
        GlStateManager.disableDepthTest();
        GlStateManager.depthMask(false);
        GlStateManager.disableAlphaTest();
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        GlStateManager.enableTexture();
        GlStateManager.bindTexture(tex);
        if (alpha < 1f) {
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        } else {
            GlStateManager.disableBlend();
        }
        GlStateManager.color(1f, 1f, 1f, alpha);
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_QUADS, VertexFormats.POSITION_TEXTURE);
        b.vertex(0, h, 0).texture(0, 0).next();
        b.vertex(w, h, 0).texture(1, 0).next();
        b.vertex(w, 0, 0).texture(1, 1).next();
        b.vertex(0, 0, 0).texture(0, 1).next();
        t.draw();
        GlStateManager.color(1f, 1f, 1f, 1f);
        GlStateManager.disableBlend();
        GlStateManager.depthMask(true);
        GlStateManager.enableDepthTest();
        GlStateManager.enableAlphaTest();
    }

    public static void onResize() { historyValid = false; }
}
