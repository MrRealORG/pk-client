package gg.pk.legacy.mixin;

import com.mojang.blaze3d.platform.GlStateManager;
import gg.pk.legacy.config.PkConfig;
import gg.pk.legacy.hud.Hud;
import gg.pk.legacy.mods.Features;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.util.Window;
import net.minecraft.scoreboard.ScoreboardObjective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void pk$hud(float tickDelta, CallbackInfo ci) { Hud.render(tickDelta); }

    /** Vanilla decides when a crosshair shows; PK only swaps how it looks. */
    @Inject(method = "showCrosshair", at = @At("RETURN"), cancellable = true)
    private void pk$crosshair(CallbackInfoReturnable<Boolean> cir) {
        Features.vanillaShowsCrosshair = cir.getReturnValueZ();
        if (cir.getReturnValueZ() && PkConfig.get().crosshair) cir.setReturnValue(false);
    }

    @Inject(method = "renderScoreboardObjective", at = @At("HEAD"), cancellable = true)
    private void pk$sbHead(ScoreboardObjective o, Window w, CallbackInfo ci) {
        PkConfig c = PkConfig.get();
        if (!c.scoreboard) return;
        if (c.scoreboardHide) { ci.cancel(); return; }
        float s = c.scoreboardScale / 100f;
        GlStateManager.pushMatrix();
        if (Math.abs(s - 1f) > 0.01f) {
            float rx = w.getWidth(), cy = w.getHeight() / 2f;
            GlStateManager.translate(rx, cy, 0);
            GlStateManager.scale(s, s, 1f);
            GlStateManager.translate(-rx, -cy, 0);
        }
    }

    @Inject(method = "renderScoreboardObjective", at = @At("RETURN"))
    private void pk$sbTail(ScoreboardObjective o, Window w, CallbackInfo ci) {
        PkConfig c = PkConfig.get();
        if (c.scoreboard && !c.scoreboardHide) GlStateManager.popMatrix();
    }

    /** Hides the red score numbers ("§c<number>") when asked. */
    @Redirect(method = "renderScoreboardObjective", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/font/TextRenderer;draw(Ljava/lang/String;III)I"))
    private int pk$sbText(TextRenderer tr, String s, int x, int y, int color) {
        PkConfig c = PkConfig.get();
        if (c.scoreboard && !c.scoreboardNumbers && s != null && s.matches("\u00a7c-?\\d+")) return 0;
        return tr.draw(s, x, y, color);
    }
}
