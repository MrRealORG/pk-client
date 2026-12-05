package gg.pk.client.mixin;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Particle limit: particles spawned further than the set distance from the camera are skipped (look only). */
@Mixin(ParticleManager.class)
public class ParticleLimitPkMixin {
    @Inject(method = "addParticle(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void pk$limit(Particle particle, CallbackInfo ci) {
        PkConfig c = PkConfig.get();
        if (!c.particleLimit || particle == null) return;
        var cam = MinecraftClient.getInstance().gameRenderer.getCamera();
        if (cam == null || !cam.isReady()) return;
        var b = particle.getBoundingBox();
        double dx = (b.minX + b.maxX) * 0.5 - cam.getPos().x, dy = (b.minY + b.maxY) * 0.5 - cam.getPos().y, dz = (b.minZ + b.maxZ) * 0.5 - cam.getPos().z;
        double d = c.particleDistance;
        if (dx * dx + dy * dy + dz * dz > d * d) ci.cancel();
    }
}
