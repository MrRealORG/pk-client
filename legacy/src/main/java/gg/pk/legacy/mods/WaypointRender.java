package gg.pk.legacy.mods;

import com.mojang.blaze3d.platform.GlStateManager;
import gg.pk.legacy.config.PkConfig;
import gg.pk.legacy.util.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.entity.Entity;
import org.lwjgl.opengl.GL11;

/**
 * Waypoints in the world: a soft beam and a name tag with the distance. Only your own saved points for this
 * world/server and dimension; no information about other players or blocks (not an ESP).
 */
public final class WaypointRender {
    private WaypointRender() {}

    public static void render(float tickDelta) {
        PkConfig c = PkConfig.get();
        MinecraftClient mc = MinecraftClient.getInstance();
        Entity cam = mc.getCameraEntity();
        if (!c.waypoints || cam == null || mc.world == null || c.waypointList.isEmpty() || mc.options.hudHidden) return;
        EntityRenderDispatcher d = mc.getEntityRenderManager();
        double cx = d.cameraX, cy = d.cameraY, cz = d.cameraZ;
        String world = Features.worldKey();
        GlStateManager.pushMatrix();
        try {
            GlStateManager.disableLighting();
            GlStateManager.disableFog();
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GlStateManager.depthMask(false);
            for (PkConfig.Waypoint w : c.waypointList) {
                if (!w.visible || w.dimension != cam.dimension || w.world == null || !w.world.equals(world)) continue;
                double x = w.x + 0.5 - cx, y = w.y - cy, z = w.z + 0.5 - cz;
                double dist = Math.sqrt(x * x + y * y + z * z);
                int col = Colors.parse(w.color, Colors.ACCENT);
                if (c.waypointBeams) beam(x, y, z, col, Math.max(8, 256 - w.y));
                label(mc, d, w.name, (int) Math.round(dist), x, y, z, dist, col);
            }
        } finally {
            GlStateManager.depthMask(true);
            GlStateManager.enableDepthTest();
            GlStateManager.enableTexture();
            GlStateManager.disableBlend();
            GlStateManager.color(1f, 1f, 1f, 1f);
            GlStateManager.popMatrix();
        }
    }

    private static void beam(double x, double y, double z, int col, double top) {
        GlStateManager.disableTexture();
        GlStateManager.enableDepthTest();
        GlStateManager.disableCull();
        float r = ((col >> 16) & 0xFF) / 255f, g = ((col >> 8) & 0xFF) / 255f, b = (col & 0xFF) / 255f;
        double s = 0.12;
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < 2; i++) {
            double ox = i == 0 ? s : 0, oz = i == 0 ? 0 : s;
            GL11.glColor4f(r, g, b, 0.45f);
            GL11.glVertex3d(x - ox, y, z - oz);
            GL11.glVertex3d(x + ox, y, z + oz);
            GL11.glColor4f(r, g, b, 0.0f);
            GL11.glVertex3d(x + ox, y + top, z + oz);
            GL11.glVertex3d(x - ox, y + top, z - oz);
        }
        GL11.glEnd();
        GlStateManager.enableCull();
        GlStateManager.enableTexture();
    }

    private static void label(MinecraftClient mc, EntityRenderDispatcher d, String name, int meters, double x, double y, double z,
                              double dist, int col) {
        // keep the tag readable: pull far tags in to 12 blocks and scale them so they look the same size
        double max = 12;
        double k = dist > max ? max / dist : 1;
        double lx = x * k, ly = (y + 1.6) * k, lz = z * k;
        float scale = (float) (0.025 * (dist > max ? max / 6 : Math.max(1, dist / 6)));
        TextRenderer f = mc.textRenderer;
        String text = (name == null ? "Waypoint" : name) + "  " + meters + "m";
        GlStateManager.pushMatrix();
        GlStateManager.translate(lx, ly, lz);
        GlStateManager.rotate(-d.yaw, 0f, 1f, 0f);
        GlStateManager.rotate(mc.options.perspective == 2 ? -d.pitch : d.pitch, 1f, 0f, 0f);
        GlStateManager.scale(-scale, -scale, scale);
        GlStateManager.disableDepthTest();
        int w = f.getStringWidth(text) / 2;
        GlStateManager.disableTexture();
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glColor4f(0.06f, 0.07f, 0.09f, 0.72f);
        GL11.glVertex3d(-w - 4, -3, 0); GL11.glVertex3d(-w - 4, 10, 0); GL11.glVertex3d(w + 4, 10, 0); GL11.glVertex3d(w + 4, -3, 0);
        GL11.glColor4f(((col >> 16) & 0xFF) / 255f, ((col >> 8) & 0xFF) / 255f, (col & 0xFF) / 255f, 1f);
        GL11.glVertex3d(-w - 4, -3, 0); GL11.glVertex3d(-w - 4, 10, 0); GL11.glVertex3d(-w - 2, 10, 0); GL11.glVertex3d(-w - 2, -3, 0);
        GL11.glEnd();
        GlStateManager.enableTexture();
        GlStateManager.color(1f, 1f, 1f, 1f);
        f.draw(text, -w, 0, 0xFFFFFFFF);
        GlStateManager.enableDepthTest();
        GlStateManager.popMatrix();
    }
}
