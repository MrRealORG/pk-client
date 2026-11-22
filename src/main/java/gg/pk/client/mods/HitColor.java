package gg.pk.client.mods;

import com.mojang.blaze3d.systems.RenderSystem;
import gg.pk.client.config.PkConfig;
import gg.pk.client.mixin.OverlayTextureAccessor;
import gg.pk.client.util.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import org.lwjgl.opengl.GL13;

/**
 * Hit colour: the flash a mob or player shows when hurt. Minecraft draws it from a tiny 16x16 overlay texture
 * whose top half is the hurt colour (70% red). PK repaints those pixels with your colour and strength, and paints
 * vanilla's values back when you turn it off. Purely visual.
 */
public final class HitColor {
    private static final int VANILLA = 0xB2FF0000;

    private HitColor() {}

    public static int hurtArgb() {
        PkConfig c = PkConfig.get();
        if (!c.hitColorCustom) return VANILLA;
        Integer rgb = Colors.parseHex(c.hitColor);
        int a = Math.round(c.hitOpacity / 100f * 255f);
        return (a << 24) | ((rgb == null ? 0xFFFF0000 : rgb) & 0xFFFFFF);
    }

    /** Paints the hurt rows of an overlay texture's image (no upload). */
    public static void paint(OverlayTexture overlay) {
        NativeImageBackedTexture tex = ((OverlayTextureAccessor) overlay).pk$texture();
        NativeImage img = tex.getImage();
        if (img == null) return;
        int c = hurtArgb();
        for (int y = 0; y < 8; y++) for (int x = 0; x < 16; x++) img.setColorArgb(x, y, c);
    }

    /** Repaints and re-uploads the game's overlay texture. Render thread only. */
    public static void apply() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.gameRenderer == null || !RenderSystem.isOnRenderThread()) return;
        OverlayTexture overlay = mc.gameRenderer.getOverlayTexture();
        paint(overlay);
        RenderSystem.activeTexture(GL13.GL_TEXTURE1);
        ((OverlayTextureAccessor) overlay).pk$texture().upload();
        RenderSystem.activeTexture(GL13.GL_TEXTURE0);
    }
}
