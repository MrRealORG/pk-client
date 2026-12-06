package gg.pk.legacy.mixin;

import gg.pk.legacy.PkLegacy;
import gg.pk.legacy.mods.Features;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerInventory;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void pk$tick(CallbackInfo ci) { PkLegacy.tick(); }

    /** Remembers what you hit and how far it was (display only: reach is never changed). */
    @Inject(method = "doAttack", at = @At("HEAD"))
    private void pk$attack(CallbackInfo ci) { Features.onAttack(); }

    /** While zooming, the mouse wheel zooms instead of changing the hotbar slot. */
    @Redirect(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/PlayerInventory;scrollInHotbar(I)V"))
    private void pk$scroll(PlayerInventory inv, int dWheel) {
        if (Features.zooming() && gg.pk.legacy.config.PkConfig.get().zoomScroll) { Features.onZoomScroll(dWheel); return; }
        inv.scrollInHotbar(dWheel);
    }
}
