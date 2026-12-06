package gg.pk.client.mixin;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Damage tweaks: crit and sharpness particles x0..x5 (look only; they only appear when the hit really was one). */
@Mixin(ClientPlayerEntity.class)
public class ClientPlayerParticlesPkMixin {
    @Inject(method = "addCritParticles", at = @At("HEAD"), cancellable = true, require = 0)
    private void pk$crit(Entity target, CallbackInfo ci) { pk$more(target, ParticleTypes.CRIT, ci); }

    @Inject(method = "addEnchantedHitParticles", at = @At("HEAD"), cancellable = true, require = 0)
    private void pk$sharp(Entity target, CallbackInfo ci) { pk$more(target, ParticleTypes.ENCHANTED_HIT, ci); }

    @Unique
    private static void pk$more(Entity target, ParticleEffect type, CallbackInfo ci) {
        PkConfig c = PkConfig.get();
        if (!c.damageTweaks || c.critParticles == 100) return;
        ci.cancel();
        int times = gg.pk.client.mods.DamageTweaks.emitters(c.critParticles, Math.random());
        for (int i = 0; i < times; i++) MinecraftClient.getInstance().particleManager.addEmitter(target, type);
    }
}
