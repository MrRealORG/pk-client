package gg.pk.client.mixin;

import gg.pk.client.streamer.Streamer;
import gg.pk.client.streamer.StreamerText;
import net.minecraft.client.gui.hud.DebugHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/** Streamer mode with "Hide coordinates": the F3 screen drops the lines that give your position away. */
@Mixin(DebugHud.class)
public class DebugHudPkMixin {
    @Inject(method = "getLeftText", at = @At("RETURN"), cancellable = true, require = 0)
    private void pk$hidePos(CallbackInfoReturnable<List<String>> cir) {
        if (!StreamerText.hideCoords()) return;
        List<String> out = new ArrayList<>();
        for (String s : cir.getReturnValue()) if (!Streamer.isPositionLine(s)) out.add(s);
        cir.setReturnValue(out);
    }
}
