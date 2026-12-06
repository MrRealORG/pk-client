package gg.pk.legacy.mixin;

import gg.pk.legacy.cosmetics.CosmeticFeature;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Adds the PK cosmetics layer to every player renderer (default and slim). */
@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererMixin {
    @SuppressWarnings({"unchecked", "rawtypes"})
    @Inject(method = "<init>(Lnet/minecraft/client/render/entity/EntityRenderDispatcher;Z)V", at = @At("TAIL"))
    private void pk$cosmetics(EntityRenderDispatcher d, boolean slim, CallbackInfo ci) {
        ((java.util.List) ((LivingEntityRendererAccessor) this).pk$features()).add(new CosmeticFeature((PlayerEntityRenderer) (Object) this));
    }
}
