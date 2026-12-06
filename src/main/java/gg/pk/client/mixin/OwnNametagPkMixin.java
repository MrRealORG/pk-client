package gg.pk.client.mixin;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Own nametag: shows your own name above you in third person (F5). Never in first person, never with F1. */
@Mixin(LivingEntityRenderer.class)
public class OwnNametagPkMixin {
    @Inject(method = "hasLabel(Lnet/minecraft/entity/LivingEntity;D)Z", at = @At("RETURN"), cancellable = true, require = 0)
    private void pk$own(LivingEntity entity, double distance, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() || !PkConfig.get().ownNametag) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (entity != mc.player || mc.options.hudHidden || mc.options.getPerspective().isFirstPerson()) return;
        if (entity.isInvisible() || entity.isSneaking()) return;
        cir.setReturnValue(true);
    }
}
