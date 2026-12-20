package gg.pk.legacy.mixin;

import gg.pk.legacy.config.PkConfig;
import gg.pk.legacy.r3.R3;
import net.minecraft.client.gui.screen.ConnectScreen;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Reconnect button on 1.8.9's disconnect screen, for the server you were just on. */
@Mixin(DisconnectedScreen.class)
public abstract class R3DisconnectedMixin extends Screen {
    private static final int PK_RECONNECT = 7731;

    @Shadow @Final private Screen parent;

    @Inject(method = "init", at = @At("TAIL"))
    private void pk$reconnect(CallbackInfo ci) {
        if (R3.lastServer() != null && PkConfig.get().reconnectButton)
            this.buttons.add(new ButtonWidget(PK_RECONNECT, this.width / 2 - 100, this.height - 30, "Reconnect"));
    }

    @Inject(method = "buttonClicked", at = @At("HEAD"), cancellable = true)
    private void pk$click(ButtonWidget b, CallbackInfo ci) {
        if (b.id == PK_RECONNECT && R3.lastServer() != null) {
            this.client.setScreen(new ConnectScreen(this.parent, this.client, R3.lastServer()));
            ci.cancel();
        }
    }
}
