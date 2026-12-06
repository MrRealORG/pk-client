package gg.pk.legacy.cosmetics;

import com.mojang.blaze3d.platform.GlStateManager;
import gg.pk.legacy.PkLegacy;
import gg.pk.legacy.config.PkConfig;
import gg.pk.legacy.util.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.opengl.GL11;

import java.util.Map;

/**
 * Draws the ten PK cosmetics on players in 1.8.9 (a feature layer added to every PlayerEntityRenderer). Geometry is
 * the same as the 1.21 client: boxes in model pixel units (y down, front = -z), coloured, lit by the game's entity
 * light, no texture, no capes. Hidden on invisible players; head items hidden under a helmet (option).
 */
public final class CosmeticFeature implements FeatureRenderer<AbstractClientPlayerEntity> {
    private final PlayerEntityRenderer renderer;

    public CosmeticFeature(PlayerEntityRenderer renderer) { this.renderer = renderer; }

    @Override
    public void render(AbstractClientPlayerEntity p, float limbAngle, float limbDistance, float tickDelta, float age,
                       float headYaw, float headPitch, float scale) {
        Map<String, String> slots = PkLegacy.cosmeticsFor(p);
        if (slots == null || slots.isEmpty() || p.isInvisible()) return;
        try {
            PlayerEntityModel model = renderer.getModel();
            int accent = Colors.parse(PkConfig.get().cosmeticColor, Colors.ACCENT);
            boolean helmet = p.getArmorSlot(3) != null;
            float t = p.ticksAlive + tickDelta;
            GlStateManager.disableTexture();
            GlStateManager.enableRescaleNormal();
            for (Map.Entry<String, String> e : slots.entrySet()) {
                Cosmetics.Cosmetic c = Cosmetics.get(e.getValue());
                if (c == null || !c.slot.id.equals(e.getKey())) continue;
                if (c.slot == Cosmetics.Slot.HEAD && helmet && PkConfig.get().cosmeticsHideWithHelmet) continue;
                GlStateManager.pushMatrix();
                if (p.isSneaking()) GlStateManager.translate(0f, 0.2f, 0f);
                if (c.slot == Cosmetics.Slot.HEAD || c.slot == Cosmetics.Slot.ABOVE) model.head.preRender(0.0625f);
                else if (c.slot == Cosmetics.Slot.NECK || c.slot == Cosmetics.Slot.BACK) model.body.preRender(0.0625f);
                GlStateManager.scale(0.0625f, 0.0625f, 0.0625f);
                draw(c.id, accent, t);
                GlStateManager.popMatrix();
            }
        } catch (RuntimeException ignored) {
            // a broken cosmetic must never break player rendering
        } finally {
            GlStateManager.enableTexture();
            GlStateManager.color(1f, 1f, 1f, 1f);
        }
    }

    @Override
    public boolean combineTextures() { return false; }

    /** Same shapes as the 1.21 client's CosmeticRenderer. */
    static void draw(String id, int accent, float t) {
        int dark = 0xFF1B1C22, soft = 0xFFE9ECF4, pale = 0xFFDCE3F2;
        int accentDark = Colors.mix(accent, 0xFF000000, 0.35f);
        if ("top_hat".equals(id)) {
            box(-5.5f, -8.9f, -5.5f, 5.5f, -8.2f, 5.5f, dark);
            box(-3.6f, -15f, -3.6f, 3.6f, -8.9f, 3.6f, dark);
            box(-3.7f, -10.4f, -3.7f, 3.7f, -9.2f, 3.7f, accent);
        } else if ("frost_crown".equals(id)) {
            float y0 = -10.2f, y1 = -8.4f, r = 4.4f, th = 0.8f;
            box(-r, y0, -r, r, y1, -r + th, pale);
            box(-r, y0, r - th, r, y1, r, pale);
            box(-r, y0, -r, -r + th, y1, r, pale);
            box(r - th, y0, -r, r, y1, r, pale);
            for (int i = -1; i <= 1; i++) {
                float x = i * 3f;
                box(x - 0.6f, y0 - 1.8f, -r, x + 0.6f, y0, -r + th, pale);
                box(x - 0.6f, y0 - 1.8f, r - th, x + 0.6f, y0, r, pale);
            }
            box(-0.8f, -9.8f, -r - 0.3f, 0.8f, -8.7f, -r + 0.2f, accent);
            box(-0.4f, -12.8f, -r - 0.2f, 0.4f, -12f, -r + 0.6f, accent);
        } else if ("cat_ears".equals(id)) {
            for (int s = -1; s <= 1; s += 2) {
                float cx = s * 2.6f;
                box(cx - 1.6f, -9.6f, -1f, cx + 1.6f, -8f, 0.6f, accent);
                box(cx - 1.1f, -10.8f, -0.8f, cx + 1.1f, -9.6f, 0.4f, accent);
                box(cx - 0.5f, -11.7f, -0.6f, cx + 0.5f, -10.8f, 0.2f, accent);
                box(cx - 0.9f, -9.9f, -1.1f, cx + 0.9f, -8.4f, -0.95f, 0xFFF4B6C8);
            }
        } else if ("headphones".equals(id)) {
            box(-4.9f, -9.4f, -0.9f, 4.9f, -8.4f, 0.9f, dark);
            box(-5.3f, -8.4f, -0.9f, -4.3f, -5.2f, 0.9f, dark);
            box(4.3f, -8.4f, -0.9f, 5.3f, -5.2f, 0.9f, dark);
            box(-5.9f, -5.6f, -2.1f, -4.2f, -1.6f, 2.1f, accent);
            box(4.2f, -5.6f, -2.1f, 5.9f, -1.6f, 2.1f, accent);
            box(-6.1f, -4.6f, -1.1f, -5.9f, -2.6f, 1.1f, soft);
            box(5.9f, -4.6f, -1.1f, 6.1f, -2.6f, 1.1f, soft);
        } else if ("halo".equals(id)) {
            float bob = MathHelper.sin(t * 0.08f) * 0.4f;
            GlStateManager.pushMatrix();
            GlStateManager.translate(0f, -12.2f + bob, 0f);
            GlStateManager.rotate(t * 2f, 0f, 1f, 0f);
            int n = 16;
            for (int i = 0; i < n; i++) {
                float a = (float) (i * Math.PI * 2 / n);
                float x = MathHelper.cos(a) * 4.6f, z = MathHelper.sin(a) * 4.6f;
                box(x - 0.7f, -0.4f, z - 0.7f, x + 0.7f, 0.4f, z + 0.7f, i % 2 == 0 ? accent : soft);
            }
            GlStateManager.popMatrix();
        } else if ("scarf".equals(id)) {
            box(-4.5f, -0.2f, -2.5f, 4.5f, 1.6f, 2.5f, accent);
            box(-3.4f, 1.6f, -2.7f, -1.2f, 7.4f, -2.4f, accent);
            for (int i = 0; i < 3; i++) box(-3.4f, 2.6f + i * 1.6f, -2.75f, -1.2f, 3.1f + i * 1.6f, -2.65f, accentDark);
        } else if ("backpack".equals(id)) {
            box(-3.5f, 0.8f, 2.1f, 3.5f, 10.2f, 5f, 0xFF3A3F4B);
            box(-2.6f, 5.6f, 5f, 2.6f, 9.2f, 6f, 0xFF2E323C);
            box(-3.6f, 0.4f, 2f, 3.6f, 2f, 5.2f, accent);
            box(-0.6f, 6.4f, 6f, 0.6f, 7.2f, 6.2f, soft);
            box(-3.2f, 0f, -2.2f, -2.2f, 7f, -2f, accent);
            box(2.2f, 0f, -2.2f, 3.2f, 7f, -2f, accent);
        } else if ("voxel_wings".equals(id)) {
            float flap = 12f + MathHelper.sin(t * 0.12f) * 9f;
            for (int s = -1; s <= 1; s += 2) {
                GlStateManager.pushMatrix();
                GlStateManager.translate(s * 1.2f, 2.5f, 2.2f);
                GlStateManager.rotate(s * flap, 0f, 1f, 0f);
                GlStateManager.rotate(s * -12f, 0f, 0f, 1f);
                wing(s, 0f, -1.5f, 4f, 4.5f, soft);
                wing(s, 3.5f, -2.5f, 7f, 6f, soft);
                wing(s, 6.5f, -2f, 9.5f, 4f, soft);
                wing(s, 9f, -1f, 11f, 2f, accent);
                GlStateManager.popMatrix();
            }
        } else if ("orbit".equals(id)) {
            for (int i = 0; i < 3; i++) {
                float a = t * 0.09f + i * (float) (Math.PI * 2 / 3);
                float x = MathHelper.cos(a) * 10f, z = MathHelper.sin(a) * 10f;
                float y = 6f + MathHelper.sin(t * 0.07f + i * 2.1f) * 5f;
                GlStateManager.pushMatrix();
                GlStateManager.translate(x, y, z);
                GlStateManager.rotate(t * 4f + i * 40f, 0f, 1f, 0f);
                GlStateManager.rotate(45f, 1f, 0f, 0f);
                box(-0.9f, -0.9f, -0.9f, 0.9f, 0.9f, 0.9f, i == 1 ? soft : accent);
                GlStateManager.popMatrix();
            }
        } else if ("cube_buddy".equals(id)) {
            float bob = MathHelper.sin(t * 0.1f) * 1.2f;
            GlStateManager.pushMatrix();
            GlStateManager.translate(10f, -6f + bob, 1f);
            GlStateManager.rotate(MathHelper.sin(t * 0.03f) * 25f, 0f, 1f, 0f);
            box(-2.5f, -2.5f, -2.5f, 2.5f, 2.5f, 2.5f, accent);
            box(-1.6f, -1.2f, -2.75f, -0.6f, 0.2f, -2.5f, dark);
            box(0.6f, -1.2f, -2.75f, 1.6f, 0.2f, -2.5f, dark);
            box(-0.25f, -4.2f, -0.25f, 0.25f, -2.5f, 0.25f, dark);
            box(-0.6f, -5.2f, -0.6f, 0.6f, -4f, 0.6f, soft);
            GlStateManager.popMatrix();
        }
    }

    private static void wing(float s, float from, float y, float to, float h, int color) {
        float x1 = s * from, x2 = s * to;
        box(Math.min(x1, x2), y, 0f, Math.max(x1, x2), y + h, 0.8f, color);
    }

    /** Axis-aligned box with per-face normals (lit by the game's entity lighting). */
    static void box(float x1, float y1, float z1, float x2, float y2, float z2, int argb) {
        GlStateManager.color(((argb >> 16) & 0xFF) / 255f, ((argb >> 8) & 0xFF) / 255f, (argb & 0xFF) / 255f, 1f);
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glNormal3f(0, 0, -1);
        GL11.glVertex3f(x1, y1, z1); GL11.glVertex3f(x2, y1, z1); GL11.glVertex3f(x2, y2, z1); GL11.glVertex3f(x1, y2, z1);
        GL11.glNormal3f(0, 0, 1);
        GL11.glVertex3f(x1, y1, z2); GL11.glVertex3f(x1, y2, z2); GL11.glVertex3f(x2, y2, z2); GL11.glVertex3f(x2, y1, z2);
        GL11.glNormal3f(0, -1, 0);
        GL11.glVertex3f(x1, y1, z1); GL11.glVertex3f(x1, y1, z2); GL11.glVertex3f(x2, y1, z2); GL11.glVertex3f(x2, y1, z1);
        GL11.glNormal3f(0, 1, 0);
        GL11.glVertex3f(x1, y2, z1); GL11.glVertex3f(x2, y2, z1); GL11.glVertex3f(x2, y2, z2); GL11.glVertex3f(x1, y2, z2);
        GL11.glNormal3f(-1, 0, 0);
        GL11.glVertex3f(x1, y1, z1); GL11.glVertex3f(x1, y2, z1); GL11.glVertex3f(x1, y2, z2); GL11.glVertex3f(x1, y1, z2);
        GL11.glNormal3f(1, 0, 0);
        GL11.glVertex3f(x2, y1, z1); GL11.glVertex3f(x2, y1, z2); GL11.glVertex3f(x2, y2, z2); GL11.glVertex3f(x2, y2, z1);
        GL11.glEnd();
    }
}
