package gg.pk.legacy.mixin;

import gg.pk.legacy.config.PkConfig;
import gg.pk.legacy.util.Colors;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.nio.FloatBuffer;

/**
 * Hit colour: swaps vanilla's red hurt tint (1, 0, 0, 0.3) for the player's colour. The creeper flash and every other
 * tint are left alone. Look only.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Redirect(method = "method_10252", at = @At(value = "INVOKE",
            target = "Lorg/lwjgl/opengl/GL11;glTexEnv(IILjava/nio/FloatBuffer;)V", remap = false))
    private void pk$hitColor(int target, int pname, FloatBuffer buf) {
        PkConfig c = PkConfig.get();
        if (c.hitColor && buf.limit() >= 4 && buf.get(0) == 1f && buf.get(1) == 0f && buf.get(2) == 0f
                && Math.abs(buf.get(3) - 0.3f) < 0.001f) {
            int col = Colors.parse(c.hitColorValue, Colors.ACCENT);
            buf.put(0, ((col >> 16) & 0xFF) / 255f);
            buf.put(1, ((col >> 8) & 0xFF) / 255f);
            buf.put(2, (col & 0xFF) / 255f);
            buf.put(3, c.hitColorAlpha / 100f);
        }
        GL11.glTexEnv(target, pname, buf);
    }
}
