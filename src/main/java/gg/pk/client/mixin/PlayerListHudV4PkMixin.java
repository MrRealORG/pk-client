package gg.pk.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import gg.pk.client.config.PkConfig;
import gg.pk.client.tablist.TabTweaks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/** Tab list tweaks: numeric ping, player heads on every server, sorting (look only). */
@Mixin(PlayerListHud.class)
public class PlayerListHudV4PkMixin {
    @Inject(method = "renderLatencyIcon", at = @At("HEAD"), cancellable = true, require = 0)
    private void pk$ping(DrawContext ctx, int width, int x, int y, PlayerListEntry entry, CallbackInfo ci) {
        PkConfig c = PkConfig.get();
        if (!c.tabTweaks || !c.tabNumericPing) return;
        ci.cancel();
        var tr = MinecraftClient.getInstance().textRenderer;
        String t = TabTweaks.pingText(entry.getLatency());
        var m = ctx.getMatrices();
        m.push();
        float s = 0.75f;
        m.translate(x + width - 1 - tr.getWidth(t) * s, y + 1.5f, 0);
        m.scale(s, s, 1f);
        ctx.drawText(tr, t, 0, 0, TabTweaks.pingColor(entry.getLatency()), true);
        m.pop();
    }

    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/ClientConnection;isEncrypted()Z"), require = 0)
    private boolean pk$heads(boolean encrypted) {
        PkConfig c = PkConfig.get();
        return encrypted || (c.tabTweaks && c.tabHeads);
    }

    @Inject(method = "collectPlayerEntries", at = @At("RETURN"), cancellable = true, require = 0)
    private void pk$sort(CallbackInfoReturnable<List<PlayerListEntry>> cir) {
        PkConfig c = PkConfig.get();
        if (!c.tabTweaks || "vanilla".equals(c.tabSort)) return;
        List<PlayerListEntry> l = new ArrayList<>(cir.getReturnValue());
        TabTweaks.sort(l, c.tabSort, e -> e.getProfile().getName(), PlayerListEntry::getLatency);
        cir.setReturnValue(l);
    }
}
