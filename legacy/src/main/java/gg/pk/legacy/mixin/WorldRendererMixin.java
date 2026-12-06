package gg.pk.legacy.mixin;

import com.mojang.blaze3d.platform.GlStateManager;
import gg.pk.legacy.config.PkConfig;
import gg.pk.legacy.util.Colors;
import net.minecraft.client.render.WorldRenderer;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Block outline: colour, opacity and thickness of the box around the block you look at. Look only. */
@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {
    @Redirect(method = "drawBlockOutline", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/platform/GlStateManager;color(FFFF)V", ordinal = 0))
    private void pk$outlineColor(float r, float g, float b, float a) {
        PkConfig c = PkConfig.get();
        if (!c.blockOutline) { GlStateManager.color(r, g, b, a); return; }
        int col = Colors.parse(c.outlineColor, Colors.ACCENT);
        GlStateManager.color(((col >> 16) & 0xFF) / 255f, ((col >> 8) & 0xFF) / 255f, (col & 0xFF) / 255f, c.outlineAlpha / 100f);
    }

    @Redirect(method = "drawBlockOutline", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glLineWidth(F)V", remap = false))
    private void pk$outlineWidth(float w) {
        PkConfig c = PkConfig.get();
        GL11.glLineWidth(c.blockOutline ? Math.max(1, Math.min(5, c.outlineWidth)) : w);
    }
}
