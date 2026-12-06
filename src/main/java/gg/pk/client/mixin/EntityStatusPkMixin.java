package gg.pk.client.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Totem pops and deaths (entity status 35 / 3) for the totem readouts. Reads the packet only, changes nothing. */
@Mixin(ClientPlayNetworkHandler.class)
public class EntityStatusPkMixin {
    @Inject(method = "onEntityStatus", at = @At("HEAD"), require = 0)
    private void pk$totems(EntityStatusS2CPacket packet, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!mc.isOnThread() || mc.world == null) return;   // the netty-thread call is re-run on the client thread
        byte s = packet.getStatus();
        if (s != 35 && s != 3) return;
        var e = packet.getEntity(mc.world);
        if (e != null) gg.pk.client.mods.Totems.onStatus(e, s);
    }
}
