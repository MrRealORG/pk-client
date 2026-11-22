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
    /** Custom crosshair: replaces only the vanilla crosshair sprite; vanilla still decides when it shows. */
    @org.spongepowered.asm.mixin.injection.Redirect(method = "renderCrosshair", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Ljava/util/function/Function;Lnet/minecraft/util/Identifier;IIII)V",
            ordinal = 0))
    private void pk$crosshair(DrawContext ctx, java.util.function.Function<net.minecraft.util.Identifier, net.minecraft.client.render.RenderLayer> layer,
                              net.minecraft.util.Identifier sprite, int x, int y, int w, int h) {
        if (PkConfig.get().crosshairCustom) gg.pk.client.mods.Crosshair.renderInGame(ctx);
        else ctx.drawGuiTexture(layer, sprite, x, y, w, h);
    }

    @Inject(method = "renderStatusEffectOverlay", at = @At("HEAD"), cancellable = true)
    private void pk$potions(DrawContext ctx, RenderTickCounter tick, CallbackInfo ci) {
        if (PkConfig.get().hudPotions) ci.cancel();
    }
}
