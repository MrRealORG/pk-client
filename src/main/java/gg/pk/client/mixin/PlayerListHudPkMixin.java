package gg.pk.client.mixin;

import gg.pk.client.pk.PkSocial;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** PK mark + role badge in the tab list; your own row shows your PK name. */
@Mixin(PlayerListHud.class)
public class PlayerListHudPkMixin {
    @Inject(method = "getPlayerName", at = @At("RETURN"), cancellable = true)
    private void pk$name(PlayerListEntry entry, CallbackInfoReturnable<Text> cir) {
        Text t = PkSocial.tabName(entry, cir.getReturnValue());
        Text scrubbed = gg.pk.client.streamer.StreamerText.scrub(t);   // v4 streamer mode
        if (scrubbed != t) { cir.setReturnValue(scrubbed); return; }
        if (t != cir.getReturnValue()) cir.setReturnValue(t);
    }
}
