package gg.pk.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import gg.pk.client.config.PkConfig;
import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fullbright: lifts the brightness the lightmap uses. The saved Brightness setting is never changed. */
@Mixin(LightmapTextureManager.class)
public class LightmapMixin {
    @ModifyExpressionValue(method = "update", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/option/SimpleOption;getValue()Ljava/lang/Object;", ordinal = 1))
    private Object pk$fullbright(Object gamma) {
        return PkConfig.get().fullbright ? (Object) Double.valueOf(12.0) : gamma;
    }
}
