package gg.pk.client.mixin;

import gg.pk.client.visual.ColorFilterRenderer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.Pool;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Shadow @Final private MinecraftClient client;
    @Shadow @Final private Pool pool;

    /** Colour filter, then motion blur, on the world image only: runs before the HUD and menus are drawn. */
    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/GameRenderer;renderWorld(Lnet/minecraft/client/render/RenderTickCounter;)V",
            shift = At.Shift.AFTER), require = 0)
    private void pk$colorFilter(RenderTickCounter counter, boolean tick, CallbackInfo ci) {
        ColorFilterRenderer.apply(this.client, this.pool);
        gg.pk.client.visual.MotionBlur.apply(this.client);
    }
}
