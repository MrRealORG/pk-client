package gg.pk.client.mixin;

import gg.pk.client.mods.HitColor;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.texture.NativeImageBackedTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hit colour: paints PK's hurt colour into the overlay texture before Minecraft uploads it. */
@Mixin(OverlayTexture.class)
public class OverlayTextureMixin {
    @Inject(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/texture/NativeImage;upload(IIIIIIIZ)V"))
    private void pk$hitColour(CallbackInfo ci) {
        HitColor.paint((OverlayTexture) (Object) this);
    }
}
