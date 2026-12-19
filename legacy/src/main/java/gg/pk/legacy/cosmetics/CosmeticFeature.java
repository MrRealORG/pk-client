package gg.pk.legacy.cosmetics;

import com.mojang.blaze3d.platform.GlStateManager;
import gg.pk.legacy.PkLegacy;
import gg.pk.legacy.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.util.Identifier;
import org.lwjgl.opengl.GL11;

import java.util.Map;

/**
 * Draws PK cosmetics v2 on players in 1.8.9 (a feature layer added to every PlayerEntityRenderer). Models,
 * animations and particles come from the shared catalogue through {@link CosmeticEngine} (same file and engine as
 * the 1.21 client); this class sets the anchor (head / body / root) and writes the quads with the shared atlas
 * texture. LOD: past 20 blocks detail parts and particles are dropped, past 48 blocks nothing is drawn. "Reduce
 * cosmetics" turns particles off. Nothing worn = no work. Hidden on invisible players; head items hidden under a
 * helmet (option). No capes. Emote effects never play here (1.8.9 has no emotes yet).
 */
public final class CosmeticFeature implements FeatureRenderer<AbstractClientPlayerEntity> {
    private static final Identifier ATLAS = new Identifier("pk-client", "textures/cosmetics/atlas.png");
    private static final double FAR_SQ = 20 * 20, CULL_SQ = 48 * 48;
    private final PlayerEntityRenderer renderer;
    private final CosmeticEngine.Ctx ctx = new CosmeticEngine.Ctx();
    private final float[] uv = new float[4];
    private final CosmeticEngine.Sink sink = new CosmeticEngine.Sink() {
        public void quad(float[] v, float nx, float ny, float nz, int rgb, int material, boolean glow) {
            CosmeticEngine.cellUv(material, uv);
            GlStateManager.color(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f, 1f);
            GL11.glNormal3f(nx, ny, nz);
            GL11.glTexCoord2f(uv[0], uv[1]); GL11.glVertex3f(v[0], v[1], v[2]);
            GL11.glTexCoord2f(uv[2], uv[1]); GL11.glVertex3f(v[3], v[4], v[5]);
            GL11.glTexCoord2f(uv[2], uv[3]); GL11.glVertex3f(v[6], v[7], v[8]);
            GL11.glTexCoord2f(uv[0], uv[3]); GL11.glVertex3f(v[9], v[10], v[11]);
        }
    };

    public CosmeticFeature(PlayerEntityRenderer renderer) { this.renderer = renderer; }

    @Override
    public void render(AbstractClientPlayerEntity p, float limbAngle, float limbDistance, float tickDelta, float age,
                       float headYaw, float headPitch, float scale) {
        Map<String, String> slots = PkLegacy.cosmeticsFor(p);
        if (slots == null || slots.isEmpty() || p.isInvisible()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        double d2 = 0;
        if (mc.player != null && mc.player != p) {
            double dx = p.x - mc.player.x, dy = p.y - mc.player.y, dz = p.z - mc.player.z;
            d2 = dx * dx + dy * dy + dz * dz;
        }
        if (d2 > CULL_SQ) return;
        PkConfig cfg = PkConfig.get();
        boolean self = mc.player != null && p.getUuid().equals(mc.player.getUuid());
        try {
            PlayerEntityModel model = renderer.getModel();
            boolean helmet = p.getArmorSlot(3) != null;
            ctx.t = p.ticksAlive + tickDelta;
            ctx.walk = Math.min(1f, limbDistance);
            ctx.far = d2 > FAR_SQ;
            ctx.particles = !cfg.cosmeticsReduced;
            ctx.effAge = -1;
            ctx.budget = CosmeticEngine.PARTICLE_BUDGET;
            mc.getTextureManager().bindTexture(ATLAS);
            GlStateManager.enableTexture();
            GlStateManager.enableRescaleNormal();
            for (Map.Entry<String, String> e : slots.entrySet()) {
                CosmeticEngine.Item it = CosmeticEngine.catalog().get(e.getValue());
                if (it == null || !it.slot.equals(e.getKey())) continue;
                if ("head".equals(it.slot) && helmet && cfg.cosmeticsHideWithHelmet) continue;
                Integer tint = null;
                if (self) {
                    String c = cfg.cosmeticColors.get(it.slot);
                    if (c == null || c.isEmpty()) c = cfg.cosmeticColor;
                    int h = CosmeticEngine.hex(c, -1);
                    if (h >= 0) tint = h;
                }
                CosmeticEngine.palette(it, tint, ctx.pal);
                GlStateManager.pushMatrix();
                if (p.isSneaking()) GlStateManager.translate(0f, 0.2f, 0f);
                if ("head".equals(it.anchor)) model.head.preRender(0.0625f);
                else if ("body".equals(it.anchor)) model.body.preRender(0.0625f);
                GlStateManager.scale(0.0625f, 0.0625f, 0.0625f);
                GL11.glBegin(GL11.GL_QUADS);
                int used;
                try { used = CosmeticEngine.render(it, ctx, sink); } finally { GL11.glEnd(); }
                ctx.budget = Math.max(0, ctx.budget - used);
                GlStateManager.popMatrix();
            }
        } catch (RuntimeException ignored) {
            // a broken cosmetic must never break player rendering
        } finally {
            GlStateManager.color(1f, 1f, 1f, 1f);
        }
    }

    @Override
    public boolean combineTextures() { return false; }
}
