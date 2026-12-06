package gg.pk.client.mixin;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.scoreboard.ScoreboardEntry;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.number.NumberFormat;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Scoreboard tweaks (look only): hide the sidebar, hide the red numbers, scale it from the right edge. */
@Mixin(InGameHud.class)
public class ScoreboardPkMixin {
    @Unique private boolean pk$scaled;

    @Inject(method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/scoreboard/ScoreboardObjective;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void pk$sidebarStart(DrawContext ctx, ScoreboardObjective objective, CallbackInfo ci) {
        PkConfig c = PkConfig.get();
        pk$scaled = false;
        if (!c.scoreboardTweaks) return;
        if (c.scoreboardHide) { ci.cancel(); return; }
        if (c.scoreboardScale != 100) {
            float s = c.scoreboardScale / 100f;
            float w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
            ctx.getMatrices().push();
            ctx.getMatrices().translate(w, h / 2f, 0f);
            ctx.getMatrices().scale(s, s, 1f);
            ctx.getMatrices().translate(-w, -h / 2f, 0f);
            pk$scaled = true;
        }
    }

    @Inject(method = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/scoreboard/ScoreboardObjective;)V",
            at = @At("RETURN"), require = 0)
    private void pk$sidebarEnd(DrawContext ctx, ScoreboardObjective objective, CallbackInfo ci) {
        if (pk$scaled) { ctx.getMatrices().pop(); pk$scaled = false; }
    }

    @Redirect(method = "method_55439", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/scoreboard/ScoreboardEntry;formatted(Lnet/minecraft/scoreboard/number/NumberFormat;)Lnet/minecraft/text/MutableText;"),
            require = 0)
    private MutableText pk$numbers(ScoreboardEntry entry, NumberFormat format) {
        PkConfig c = PkConfig.get();
        if (c.scoreboardTweaks && !c.scoreboardNumbers) return Text.empty();
        return entry.formatted(format);
    }
}
