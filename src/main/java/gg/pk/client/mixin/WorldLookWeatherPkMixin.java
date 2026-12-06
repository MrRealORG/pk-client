package gg.pk.client.mixin;

import gg.pk.client.mods.WorldLook;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Weather changer: rain and thunder as the client sees them (client worlds only; the server world is untouched). */
@Mixin(World.class)
public class WorldLookWeatherPkMixin {
    @Inject(method = "getRainGradient", at = @At("HEAD"), cancellable = true, require = 0)
    private void pk$rain(float delta, CallbackInfoReturnable<Float> cir) {
        if (!((Object) this instanceof ClientWorld)) return;
        float v = WorldLook.rainOverride();
        if (v >= 0f) cir.setReturnValue(v);
    }

    @Inject(method = "getThunderGradient", at = @At("HEAD"), cancellable = true, require = 0)
    private void pk$thunder(float delta, CallbackInfoReturnable<Float> cir) {
        if (!((Object) this instanceof ClientWorld)) return;
        float v = WorldLook.thunderOverride();
        if (v >= 0f) cir.setReturnValue(v);
    }
}
