package gg.pk.legacy.render;

import com.mojang.blaze3d.platform.GlStateManager;
import gg.pk.legacy.util.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;

/**
 * 2D drawing for PK screens and HUD on 1.8.9: flat and rounded rectangles, hairlines, circles, icons from PK's own
 * icon sheet, and text. PK look: dark cards, 1-px hairlines, indigo accent, white text, no gradient text, no glow.
 */
public final class Draw {
    private Draw() {}

    public static final Identifier ICONS = new Identifier("pk-client", "textures/gui/pk_icons32.png");
    public static final String[] ICON_NAMES = {"fps", "cps", "keystrokes", "armor", "potions", "coords", "ping", "clock", "reach",
            "crosshair", "zoom", "freelook", "fullbright", "hitcolor", "outline", "lowfire", "clearwater", "itemphysics",
            "togglesprint", "togglesneak", "autogg", "waypoints", "screenshots", "chat", "party", "combo", "speed", "compass",
            "memory", "server", "day", "items", "filter", "themes", "keysounds", "star", "gear", "grid", "world", "hud",
            "search", "pk", "motionblur", "totem", "totempop", "lowtotem", "particles"};

    public static MinecraftClient mc() { return MinecraftClient.getInstance(); }

    public static TextRenderer font() { return mc().textRenderer; }

    private static void color(int argb) {
        GlStateManager.color(((argb >> 16) & 0xFF) / 255f, ((argb >> 8) & 0xFF) / 255f, (argb & 0xFF) / 255f, ((argb >>> 24) & 0xFF) / 255f);
    }

    private static void begin2d() {
        GlStateManager.enableBlend();
        GlStateManager.disableTexture();
        GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
    }

    private static void end2d() {
        GlStateManager.enableTexture();
        GlStateManager.disableBlend();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    public static void rect(float x1, float y1, float x2, float y2, int argb) {
        if ((argb >>> 24) == 0) return;
        begin2d();
        color(argb);
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_QUADS, VertexFormats.POSITION);
        b.vertex(x1, y2, 0).next();
        b.vertex(x2, y2, 0).next();
        b.vertex(x2, y1, 0).next();
        b.vertex(x1, y1, 0).next();
        t.draw();
        end2d();
    }

    /** Rounded rectangle (corner radius r in GUI px). */
    public static void round(float x1, float y1, float x2, float y2, float r, int argb) {
        if ((argb >>> 24) == 0) return;
        r = Math.max(0f, Math.min(r, Math.min(x2 - x1, y2 - y1) / 2f));
        if (r < 0.5f) { rect(x1, y1, x2, y2, argb); return; }
        begin2d();
        color(argb);
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_TRIANGLE_FAN, VertexFormats.POSITION);
        b.vertex((x1 + x2) / 2f, (y1 + y2) / 2f, 0).next();
        corner(b, x2 - r, y2 - r, r, 0);
        corner(b, x1 + r, y2 - r, r, 90);
        corner(b, x1 + r, y1 + r, r, 180);
        corner(b, x2 - r, y1 + r, r, 270);
        b.vertex(x2, y2 - r, 0).next();
        t.draw();
        end2d();
    }

    private static void corner(BufferBuilder b, float cx, float cy, float r, int startDeg) {
        int steps = r > 6 ? 8 : 5;
        for (int i = 0; i <= steps; i++) {
            double a = Math.toRadians(startDeg + 90.0 * i / steps);
            b.vertex(cx + Math.cos(a) * r, cy + Math.sin(a) * r, 0).next();
        }
    }

    /** 1-px outline of a rounded rectangle (hairline edge). */
    public static void roundOutline(float x1, float y1, float x2, float y2, float r, int argb) {
        if ((argb >>> 24) == 0) return;
        r = Math.max(0f, Math.min(r, Math.min(x2 - x1, y2 - y1) / 2f));
        begin2d();
        color(argb);
        GL11.glLineWidth(Math.max(1f, mc().width / 960f));
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_LINE_LOOP, VertexFormats.POSITION);
        corner(b, x2 - r, y2 - r, r, 0);
        corner(b, x1 + r, y2 - r, r, 90);
        corner(b, x1 + r, y1 + r, r, 180);
        corner(b, x2 - r, y1 + r, r, 270);
        t.draw();
        GL11.glLineWidth(1f);
        end2d();
    }

    /** Card: rounded fill plus hairline. */
    public static void card(float x1, float y1, float x2, float y2, float r, int fill, int line) {
        round(x1, y1, x2, y2, r, fill);
        roundOutline(x1, y1, x2, y2, r, line);
    }

    public static void circle(float cx, float cy, float radius, int argb) {
        begin2d();
        color(argb);
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_TRIANGLE_FAN, VertexFormats.POSITION);
        b.vertex(cx, cy, 0).next();
        int n = 24;
        for (int i = n; i >= 0; i--) {
            double a = Math.PI * 2 * i / n;
            b.vertex(cx + Math.cos(a) * radius, cy + Math.sin(a) * radius, 0).next();
        }
        t.draw();
        end2d();
    }

    public static void ring(float cx, float cy, float radius, float width, int argb) {
        begin2d();
        color(argb);
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_TRIANGLE_STRIP, VertexFormats.POSITION);
        int n = 32;
        for (int i = 0; i <= n; i++) {
            double a = Math.PI * 2 * i / n;
            b.vertex(cx + Math.cos(a) * (radius + width / 2), cy + Math.sin(a) * (radius + width / 2), 0).next();
            b.vertex(cx + Math.cos(a) * (radius - width / 2), cy + Math.sin(a) * (radius - width / 2), 0).next();
        }
        t.draw();
        end2d();
    }

    public static int iconIndex(String name) {
        for (int i = 0; i < ICON_NAMES.length; i++) if (ICON_NAMES[i].equals(name)) return i;
        return 41; // pk mark
    }

    /** PK icon (from PK's own 32-px sheet, 16 per row) drawn at {@code size} GUI px, tinted. */
    public static void icon(String name, float x, float y, float size, int tint) {
        int i = iconIndex(name);
        float u = (i % 16) * 32f / 512f, v = (i / 16) * 32f / 96f;
        float u2 = u + 32f / 512f, v2 = v + 32f / 96f;
        mc().getTextureManager().bindTexture(ICONS);
        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        color(tint);
        Tessellator t = Tessellator.getInstance();
        BufferBuilder b = t.getBuffer();
        b.begin(GL11.GL_QUADS, VertexFormats.POSITION_TEXTURE);
        b.vertex(x, y + size, 0).texture(u, v2).next();
        b.vertex(x + size, y + size, 0).texture(u2, v2).next();
        b.vertex(x + size, y, 0).texture(u2, v).next();
        b.vertex(x, y, 0).texture(u, v).next();
        t.draw();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    public static int text(String s, float x, float y, int argb) {
        if (((argb >>> 24) & 0xFF) < 5) return 0;
        GlStateManager.enableBlend();
        return font().draw(s, x, y, argb, false);
    }

    public static int textShadow(String s, float x, float y, int argb) {
        if (((argb >>> 24) & 0xFF) < 5) return 0;
        GlStateManager.enableBlend();
        return font().draw(s, x, y, argb, true);
    }

    public static void centered(String s, float cx, float y, int argb) { text(s, cx - width(s) / 2f, y, argb); }

    public static int width(String s) { return font().getStringWidth(s); }

    /** Scissor in GUI coordinates (1.8 has no scissor helper). */
    public static void scissor(int x, int y, int w, int h) {
        MinecraftClient mc = mc();
        net.minecraft.client.util.Window win = new net.minecraft.client.util.Window(mc);
        int s = win.getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(x * s, mc.height - (y + h) * s, Math.max(0, w * s), Math.max(0, h * s));
    }

    public static void noScissor() { GL11.glDisable(GL11.GL_SCISSOR_TEST); }

    public static int accent() { return gg.pk.legacy.PkLegacy.accent(); }

    public static int muted() { return Colors.MUTED; }
}
