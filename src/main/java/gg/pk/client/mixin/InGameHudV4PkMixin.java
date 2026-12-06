package gg.pk.client.mixin;

import gg.pk.client.config.PkConfig;
import gg.pk.client.hud.HotbarTweaks;
import gg.pk.client.hud.HungerOverlay;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** v4 HUD tweaks on the vanilla bars: saturation + hunger preview, hotbar numbers and durability, item name. */
@Mixin(InGameHud.class)
public class InGameHudV4PkMixin {
    @Inject(method = "renderFood", at = @At("TAIL"), require = 0)
    private void pk$food(DrawContext ctx, PlayerEntity player, int top, int right, CallbackInfo ci) {
        if (PkConfig.get().hungerOverlay) HungerOverlay.render(ctx, player, top, right);
    }

    @Inject(method = "renderHotbar", at = @At("TAIL"), require = 0)
    private void pk$hotbar(DrawContext ctx, RenderTickCounter tick, CallbackInfo ci) {
        if (PkConfig.get().hotbarTweaks) HotbarTweaks.render(ctx);
    }

    @Inject(method = "renderHeldItemTooltip", at = @At("HEAD"), cancellable = true, require = 0)
    private void pk$itemName(DrawContext ctx, CallbackInfo ci) {
        PkConfig c = PkConfig.get();
        if (c.hotbarTweaks && c.hotbarHideItemName) ci.cancel();
    }
}
