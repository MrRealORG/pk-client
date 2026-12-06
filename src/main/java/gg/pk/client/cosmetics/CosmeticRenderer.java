package gg.pk.client.cosmetics;

import gg.pk.client.config.PkConfig;
import gg.pk.client.pk.PkRenderState;
import gg.pk.client.util.Colors;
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
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

import java.util.Map;

/**
 * Draws PK cosmetics on players (a feature layer, like armour). Every model is a handful of coloured boxes defined
 * below in pixel units (1/16 block), on a plain white texture, so the art is PK's own. The layer follows the model
 * (head turns, sneaking, swimming), skips invisible players and spectators, and is never drawn in first person
 * because the game never draws your own body there. Look only: no hitbox, no collision, no light through walls.
 */
public final class CosmeticRenderer extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    /** 16x16 plain white texture (PK's own file). */
    public static final Identifier WHITE = Identifier.of("pk-client", "textures/cosmetics/white.png");
    private static final int FULL_BRIGHT = 0xF000F0;

    public CosmeticRenderer(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vcp, int light, PlayerEntityRenderState state, float limbAngle, float limbDistance) {
        if (state.invisible || state.spectator) return;
        Map<String, String> slots = state instanceof PkRenderState pk ? pk.pk$cosmetics() : null;
        if (slots == null || slots.isEmpty()) return;
        try {
            PlayerEntityModel model = getContextModel();
            VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE));
            int accent = 0xFF000000 | (Colors.parseHex(PkConfig.get().cosmeticColor) == null ? 0x7C83F7 : Colors.parseHex(PkConfig.get().cosmeticColor));
            float t = state.age;
            boolean helmet = state.equippedHeadStack != null && !state.equippedHeadStack.isEmpty();
            for (var e : slots.entrySet()) {
                Cosmetics.Cosmetic c = Cosmetics.get(e.getValue());
                if (c == null || !c.slot().id.equals(e.getKey())) continue;
                if (c.slot() == Cosmetics.Slot.HEAD && helmet && PkConfig.get().cosmeticsHideWithHelmet) continue;
                if (c.slot() == Cosmetics.Slot.BACK && state.isGliding) continue;   // the elytra owns the back
                matrices.push();
                model.getRootPart().rotate(matrices);
                switch (c.slot()) {
                    case HEAD, ABOVE -> model.head.rotate(matrices);
                    case NECK, BACK -> model.body.rotate(matrices);
                    default -> { }
                }
                matrices.scale(1f / 16f, 1f / 16f, 1f / 16f);
                // other players' colours come from cosmetics sync (pk.players); yours from your config
                int col = slots instanceof CosmeticState.Worn w ? w.color(c.slot().id, 0xFF7C83F7) : accent;
                draw(c.id(), matrices, vc, light, col, t);
                matrices.pop();
            }
        } catch (RuntimeException e) {
            // a broken cosmetic must never break player rendering
            org.slf4j.LoggerFactory.getLogger("PK Client").debug("PK cosmetic skipped", e);
        }
    }

    // ------------------------------------------------------------------ models (pixel units, y down, front = -z)

    private static void draw(String id, MatrixStack m, VertexConsumer vc, int light, int accent, float t) {
        int dark = 0xFF1B1C22, soft = 0xFFE9ECF4, pale = 0xFFDCE3F2;
        int accentDark = Colors.mix(accent, 0xFF000000, 0.35f);
        switch (id) {
            case "top_hat" -> {
                box(m, vc, light, -5.5f, -8.9f, -5.5f, 5.5f, -8.2f, 5.5f, dark);        // brim
                box(m, vc, light, -3.6f, -15f, -3.6f, 3.6f, -8.9f, 3.6f, dark);         // crown
                box(m, vc, light, -3.7f, -10.4f, -3.7f, 3.7f, -9.2f, 3.7f, accent);     // band
            }
            case "frost_crown" -> {
                float y0 = -10.2f, y1 = -8.4f, r = 4.4f, th = 0.8f;
                box(m, vc, light, -r, y0, -r, r, y1, -r + th, pale);
                box(m, vc, light, -r, y0, r - th, r, y1, r, pale);
                box(m, vc, light, -r, y0, -r, -r + th, y1, r, pale);
                box(m, vc, light, r - th, y0, -r, r, y1, r, pale);
                for (int i = -1; i <= 1; i++) {                                          // spikes front/back
                    float x = i * 3f;
                    box(m, vc, light, x - 0.6f, y0 - 1.8f, -r, x + 0.6f, y0, -r + th, pale);
                    box(m, vc, light, x - 0.6f, y0 - 1.8f, r - th, x + 0.6f, y0, r, pale);
                }
                box(m, vc, light, -0.8f, -9.8f, -r - 0.3f, 0.8f, -8.7f, -r + 0.2f, accent); // gem
                box(m, vc, FULL_BRIGHT, -0.4f, -12.8f, -r - 0.2f, 0.4f, -12f, -r + 0.6f, accent);
            }
            case "cat_ears" -> {
                for (int s = -1; s <= 1; s += 2) {
                    float cx = s * 2.6f;
                    box(m, vc, light, cx - 1.6f, -9.6f, -1f, cx + 1.6f, -8f, 0.6f, accent);
                    box(m, vc, light, cx - 1.1f, -10.8f, -0.8f, cx + 1.1f, -9.6f, 0.4f, accent);
                    box(m, vc, light, cx - 0.5f, -11.7f, -0.6f, cx + 0.5f, -10.8f, 0.2f, accent);
                    box(m, vc, light, cx - 0.9f, -9.9f, -1.1f, cx + 0.9f, -8.4f, -0.95f, 0xFFF4B6C8); // inner ear
                }
            }
            case "headphones" -> {
                box(m, vc, light, -4.9f, -9.4f, -0.9f, 4.9f, -8.4f, 0.9f, dark);         // band
                box(m, vc, light, -5.3f, -8.4f, -0.9f, -4.3f, -5.2f, 0.9f, dark);
                box(m, vc, light, 4.3f, -8.4f, -0.9f, 5.3f, -5.2f, 0.9f, dark);
                box(m, vc, light, -5.9f, -5.6f, -2.1f, -4.2f, -1.6f, 2.1f, accent);       // cups
                box(m, vc, light, 4.2f, -5.6f, -2.1f, 5.9f, -1.6f, 2.1f, accent);
                box(m, vc, light, -6.1f, -4.6f, -1.1f, -5.9f, -2.6f, 1.1f, soft);
                box(m, vc, light, 5.9f, -4.6f, -1.1f, 6.1f, -2.6f, 1.1f, soft);
            }
            case "halo" -> {
                float bob = MathHelper.sin(t * 0.08f) * 0.4f;
                m.push();
                m.translate(0f, -12.2f + bob, 0f);
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(t * 2f));
                int n = 16;
                for (int i = 0; i < n; i++) {
                    float a = (float) (i * Math.PI * 2 / n);
                    float x = MathHelper.cos(a) * 4.6f, z = MathHelper.sin(a) * 4.6f;
                    box(m, vc, FULL_BRIGHT, x - 0.7f, -0.4f, z - 0.7f, x + 0.7f, 0.4f, z + 0.7f, i % 2 == 0 ? accent : soft);
                }
                m.pop();
            }
            case "scarf" -> {
                box(m, vc, light, -4.5f, -0.2f, -2.5f, 4.5f, 1.6f, 2.5f, accent);
                box(m, vc, light, -3.4f, 1.6f, -2.7f, -1.2f, 7.4f, -2.4f, accent);       // hanging end
                for (int i = 0; i < 3; i++) box(m, vc, light, -3.4f, 2.6f + i * 1.6f, -2.75f, -1.2f, 3.1f + i * 1.6f, -2.65f, accentDark);
            }
            case "backpack" -> {
                box(m, vc, light, -3.5f, 0.8f, 2.1f, 3.5f, 10.2f, 5f, 0xFF3A3F4B);     // pack
                box(m, vc, light, -2.6f, 5.6f, 5f, 2.6f, 9.2f, 6f, 0xFF2E323C);          // pocket
                box(m, vc, light, -3.6f, 0.4f, 2f, 3.6f, 2f, 5.2f, accent);              // lid
                box(m, vc, light, -0.6f, 6.4f, 6f, 0.6f, 7.2f, 6.2f, soft);              // clasp
                box(m, vc, light, -3.2f, 0f, -2.2f, -2.2f, 7f, -2f, accent);             // straps (front)
                box(m, vc, light, 2.2f, 0f, -2.2f, 3.2f, 7f, -2f, accent);
            }
            case "voxel_wings" -> {
                float flap = 12f + MathHelper.sin(t * 0.12f) * 9f;
                for (int s = -1; s <= 1; s += 2) {
                    m.push();
                    m.translate(s * 1.2f, 2.5f, 2.2f);
                    m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(s * flap));
                    m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(s * -12f));
                    float sx = s;
                    wingBox(m, vc, light, sx, 0f, -1.5f, 4f, 4.5f, soft);
                    wingBox(m, vc, light, sx, 3.5f, -2.5f, 7f, 6f, soft);
                    wingBox(m, vc, light, sx, 6.5f, -2f, 9.5f, 4f, soft);
                    wingBox(m, vc, light, sx, 9f, -1f, 11f, 2f, accent);
                    m.pop();
                }
            }
            case "orbit" -> {
                for (int i = 0; i < 3; i++) {
                    float a = t * 0.09f + i * (float) (Math.PI * 2 / 3);
                    float x = MathHelper.cos(a) * 10f, z = MathHelper.sin(a) * 10f;
                    float y = 6f + MathHelper.sin(t * 0.07f + i * 2.1f) * 5f;
                    m.push();
                    m.translate(x, y, z);
                    m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(t * 4f + i * 40f));
                    m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(45f));
                    box(m, vc, FULL_BRIGHT, -0.9f, -0.9f, -0.9f, 0.9f, 0.9f, 0.9f, i == 1 ? soft : accent);
                    m.pop();
                }
            }
            case "cube_buddy" -> {
                float bob = MathHelper.sin(t * 0.1f) * 1.2f;
                m.push();
                m.translate(10f, -6f + bob, 1f);
                m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(MathHelper.sin(t * 0.03f) * 25f));
                box(m, vc, light, -2.5f, -2.5f, -2.5f, 2.5f, 2.5f, 2.5f, accent);         // body
                box(m, vc, light, -1.6f, -1.2f, -2.75f, -0.6f, 0.2f, -2.5f, dark);        // eyes
                box(m, vc, light, 0.6f, -1.2f, -2.75f, 1.6f, 0.2f, -2.5f, dark);
                box(m, vc, light, -0.25f, -4.2f, -0.25f, 0.25f, -2.5f, 0.25f, dark);      // antenna
                box(m, vc, FULL_BRIGHT, -0.6f, -5.2f, -0.6f, 0.6f, -4f, 0.6f, soft);
                m.pop();
            }
            default -> { }
        }
    }

    /** One feather block of a wing, growing outwards along x on side {@code s} (-1 left, +1 right). */
    private static void wingBox(MatrixStack m, VertexConsumer vc, int light, float s, float from, float y, float to, float h, int color) {
        float x1 = s * from, x2 = s * to;
        box(m, vc, light, Math.min(x1, x2), y, 0f, Math.max(x1, x2), y + h, 0.8f, color);
    }

    /** Axis-aligned box with per-face normals (so the game's entity lighting shades it). */
    static void box(MatrixStack m, VertexConsumer vc, int light, float x1, float y1, float z1, float x2, float y2, float z2, int argb) {
        MatrixStack.Entry e = m.peek();
        Matrix4f p = e.getPositionMatrix();
        int o = OverlayTexture.DEFAULT_UV;
        // -z (front)
        quad(vc, e, p, light, o, argb, 0, 0, -1, x1, y1, z1, x2, y1, z1, x2, y2, z1, x1, y2, z1);
        // +z
        quad(vc, e, p, light, o, argb, 0, 0, 1, x2, y1, z2, x1, y1, z2, x1, y2, z2, x2, y2, z2);
        // -x
        quad(vc, e, p, light, o, argb, -1, 0, 0, x1, y1, z2, x1, y1, z1, x1, y2, z1, x1, y2, z2);
        // +x
        quad(vc, e, p, light, o, argb, 1, 0, 0, x2, y1, z1, x2, y1, z2, x2, y2, z2, x2, y2, z1);
        // -y (top in model space)
        quad(vc, e, p, light, o, argb, 0, -1, 0, x1, y1, z2, x2, y1, z2, x2, y1, z1, x1, y1, z1);
        // +y
        quad(vc, e, p, light, o, argb, 0, 1, 0, x1, y2, z1, x2, y2, z1, x2, y2, z2, x1, y2, z2);
    }

    private static void quad(VertexConsumer vc, MatrixStack.Entry e, Matrix4f p, int light, int overlay, int argb,
                             float nx, float ny, float nz,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz) {
        v(vc, e, p, ax, ay, az, 0f, 0f, argb, overlay, light, nx, ny, nz);
        v(vc, e, p, bx, by, bz, 1f, 0f, argb, overlay, light, nx, ny, nz);
        v(vc, e, p, cx, cy, cz, 1f, 1f, argb, overlay, light, nx, ny, nz);
        v(vc, e, p, dx, dy, dz, 0f, 1f, argb, overlay, light, nx, ny, nz);
    }

    private static void v(VertexConsumer vc, MatrixStack.Entry e, Matrix4f p, float x, float y, float z, float u, float w,
                          int argb, int overlay, int light, float nx, float ny, float nz) {
        vc.vertex(p, x, y, z).color(argb).texture(u, w).overlay(overlay).light(light).normal(e, nx, ny, nz);
    }
}
