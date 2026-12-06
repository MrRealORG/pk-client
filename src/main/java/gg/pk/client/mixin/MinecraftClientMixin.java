package gg.pk.client.mixin;

import gg.pk.client.config.PkConfig;
import gg.pk.client.screen.PkTitleScreen;
import gg.pk.client.visual.FrameStats;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    /** Swaps the vanilla title screen for the PK home screen, unless the player picked the classic one. */
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen pk$titleScreen(Screen screen) {
        if (screen != null && screen.getClass() == TitleScreen.class && !PkConfig.get().classicTitleScreen && !PkTitleScreen.consumeClassicOnce()
                && !((MinecraftClient) (Object) this).isDemo()) {
            PkTitleScreen.refreshWorlds();
            return new PkTitleScreen();
        }
        if (screen != null && screen.getClass() == net.minecraft.client.gui.screen.GameMenuScreen.class
                && ((net.minecraft.client.gui.screen.GameMenuScreen) screen).shouldShowMenu() && !PkConfig.get().classicPauseScreen
                && !gg.pk.client.compat.ReplayCompat.inReplay()) {   // ReplayMod adds its replay controls to the vanilla pause menu
            return new gg.pk.client.screen.PkPauseScreen();
        }
        return screen;
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void pk$frame(boolean tick, CallbackInfo ci) {
        FrameStats.onFrame();
    }
}
