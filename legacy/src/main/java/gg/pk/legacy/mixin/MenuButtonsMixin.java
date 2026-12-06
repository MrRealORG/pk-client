package gg.pk.legacy.mixin;

import gg.pk.legacy.config.PkConfig;
import gg.pk.legacy.screen.PkMenuScreen;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A small "PK" button on the title and pause screens that opens the PK Menu (vanilla buttons are kept). */
@Mixin({TitleScreen.class, GameMenuScreen.class})
public abstract class MenuButtonsMixin extends Screen {
    private static final int PK_BUTTON = 0x504B;

    @Inject(method = "init", at = @At("TAIL"))
    private void pk$init(CallbackInfo ci) {
        if (!PkConfig.get().pkMenuButton) return;
        buttons.add(new ButtonWidget(PK_BUTTON, 4, 4, 40, 20, "PK"));
    }

    @Inject(method = "buttonClicked", at = @At("HEAD"), cancellable = true)
    private void pk$click(ButtonWidget b, CallbackInfo ci) {
        if (b.id == PK_BUTTON) {
            client.setScreen(new PkMenuScreen(this));
            ci.cancel();
        }
    }
}
