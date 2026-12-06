package gg.pk.client.mixin;

import gg.pk.client.config.PkConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.BossBarHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hide boss bars (look only; server titles and chat still arrive). */
@Mixin(BossBarHud.class)
public class BossBarPkMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
    private void pk$hide(DrawContext ctx, CallbackInfo ci) {
        if (PkConfig.get().bossBarHide) ci.cancel();
    }
}
