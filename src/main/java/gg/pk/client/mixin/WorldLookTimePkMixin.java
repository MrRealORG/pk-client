package gg.pk.client.mixin;

import gg.pk.client.mods.WorldLook;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Time changer: the client world's time of day (sky, sun, moon, light) when the player picked a fixed time. */
@Mixin(ClientWorld.Properties.class)
public class WorldLookTimePkMixin {
    @Inject(method = "getTimeOfDay", at = @At("HEAD"), cancellable = true, require = 0)
    private void pk$time(CallbackInfoReturnable<Long> cir) {
        long t = WorldLook.timeOverride();
        if (t >= 0) cir.setReturnValue(t);
    }
}
