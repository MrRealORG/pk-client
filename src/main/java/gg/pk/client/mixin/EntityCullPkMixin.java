package gg.pk.client.mixin;

import gg.pk.client.perf.EntityCull;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Entity culling: far items, armour stands, frames, mobs and projectiles are not drawn (look only). */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityCullPkMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private <E extends Entity> void pk$cull(E entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
        if (EntityCull.skip(entity, x, y, z)) cir.setReturnValue(false);
    }
}
