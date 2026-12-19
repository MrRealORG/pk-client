package gg.pk.client.cosmetics;

import gg.pk.client.config.PkConfig;
import gg.pk.client.pk.PkRenderState;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

import java.util.Map;

/**
 * Draws PK cosmetics v2 on players (a feature layer, like armour). Models, animations and particles come from the
 * shared catalogue through {@link CosmeticEngine}; this class only sets up the anchor (head / body / root of the
 * player model) and writes the engine's quads.
 *
 * <p>Batched: every cosmetic of every player goes into the same {@link RenderLayer} with ONE shared atlas texture
 * (textures/cosmetics/atlas.png), so the game draws them all in one batch. LOD: past 20 blocks detail parts and
 * particles are dropped, past 48 blocks nothing is drawn. "Reduce cosmetics" turns particles off. A player who
 * wears nothing returns before any work. The layer follows the model (head turns, sneaking, swimming), skips
 * invisible players and spectators, and is never drawn in first person (the game never draws your own body there).
 * Look only: no hitbox, no collision, no light through walls, no capes.
 */
public final class CosmeticRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    /** 64x64 grey material atlas shared by every cosmetic (PK's own pixels). */
    public static final Identifier ATLAS = Identifier.of("pk-client", "textures/cosmetics/atlas.png");
    private static final int FULL_BRIGHT = 0xF000F0;
    private static final double FAR_SQ = 20 * 20, CULL_SQ = 48 * 48;

    private final CosmeticEngine.Ctx ctx = new CosmeticEngine.Ctx();
    private final QuadSink sink = new QuadSink();

    public CosmeticRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vcp, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        if (state.invisible || state.spectator) return;
        Map<String, String> slots = state instanceof PkRenderState pk ? pk.pk$cosmetics() : null;
        if (slots == null || slots.isEmpty()) return;                      // zero cost when nothing is worn
        double d2 = state.squaredDistanceToCamera;
        if (d2 > CULL_SQ) return;
        try {
            PkConfig cfg = PkConfig.get();
            PlayerEntityModel model = getContextModel();
            sink.vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(ATLAS));
            sink.light = light;
            ctx.t = state.age;
            ctx.walk = Math.min(1f, state.limbAmplitudeMultiplier);
            ctx.far = d2 > FAR_SQ;
            ctx.particles = !cfg.cosmeticsReduced;
            ctx.budget = CosmeticEngine.PARTICLE_BUDGET;
            PkRenderState pk = (PkRenderState) state;
            ctx.effAge = pk.pk$emote() != null ? pk.pk$emoteTime() * 20f : -1f;
            boolean helmet = state.equippedHeadStack != null && !state.equippedHeadStack.isEmpty();
            CosmeticState.Worn worn = slots instanceof CosmeticState.Worn w ? w : null;
            for (var e : slots.entrySet()) {
                CosmeticEngine.Item it = CosmeticEngine.catalog().get(e.getValue());
                if (it == null || !it.slot.equals(e.getKey())) continue;
                if (("head".equals(it.slot)) && helmet && cfg.cosmeticsHideWithHelmet) continue;
                if ("back".equals(it.slot) && state.isGliding) continue;         // the elytra owns the back
                CosmeticEngine.palette(it, worn == null ? null : worn.tint(it.slot), ctx.pal);
                matrices.push();
                model.getRootPart().rotate(matrices);
                if ("head".equals(it.anchor)) model.head.rotate(matrices);
                else if ("body".equals(it.anchor)) model.body.rotate(matrices);
                matrices.scale(1f / 16f, 1f / 16f, 1f / 16f);
                sink.entry = matrices.peek();
                int used = CosmeticEngine.render(it, ctx, sink);
                ctx.budget = Math.max(0, ctx.budget - used);
                matrices.pop();
            }
        } catch (RuntimeException e) {
            // a broken cosmetic must never break player rendering
            org.slf4j.LoggerFactory.getLogger("PK Client").debug("PK cosmetic skipped", e);
        } finally {
            sink.vc = null;
            sink.entry = null;
        }
    }

    /** Writes engine quads to the batched vertex consumer (atlas UVs per material, full bright for glowing parts). */
    private static final class QuadSink implements CosmeticEngine.Sink {
        VertexConsumer vc;
        MatrixStack.Entry entry;
        int light;
        private final float[] uv = new float[4];

        @Override
        public void quad(float[] v, float nx, float ny, float nz, int rgb, int material, boolean glow) {
            Matrix4f p = entry.getPositionMatrix();
            CosmeticEngine.cellUv(material, uv);
            int argb = 0xFF000000 | rgb, l = glow ? FULL_BRIGHT : light, o = OverlayTexture.DEFAULT_UV;
            vc.vertex(p, v[0], v[1], v[2]).color(argb).texture(uv[0], uv[1]).overlay(o).light(l).normal(entry, nx, ny, nz);
            vc.vertex(p, v[3], v[4], v[5]).color(argb).texture(uv[2], uv[1]).overlay(o).light(l).normal(entry, nx, ny, nz);
            vc.vertex(p, v[6], v[7], v[8]).color(argb).texture(uv[2], uv[3]).overlay(o).light(l).normal(entry, nx, ny, nz);
            vc.vertex(p, v[9], v[10], v[11]).color(argb).texture(uv[0], uv[3]).overlay(o).light(l).normal(entry, nx, ny, nz);
        }
    }
}
