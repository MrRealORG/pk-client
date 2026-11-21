package gg.pk.client.mixin;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** When the PK potion list is on (it shows time left), the vanilla effect icons in the same corner step aside. */
@Mixin(InGameHud.class)
public class InGameHudMixin {
    @Inject(method = "renderStatusEffectOverlay", at = @At("HEAD"), cancellable = true)
    private void pk$potions(DrawContext ctx, RenderTickCounter tick, CallbackInfo ci) {
        if (PkConfig.get().hudPotions) ci.cancel();
    }
}
