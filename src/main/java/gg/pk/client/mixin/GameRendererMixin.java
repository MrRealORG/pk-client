package gg.pk.client.mixin;

import gg.pk.client.visual.ColorFilterRenderer;
import gg.pk.client.visual.MotionBlur;
import gg.pk.client.visual.PkBlur;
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

/**
 * World-image effects. Every injection is optional (require = 0): if another mod (ReplayMod, Iris...) reshapes
 * these methods, PK quietly skips the effect instead of failing to start.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Shadow @Final private MinecraftClient client;
    @Shadow @Final private Pool pool;

    /** Motion blur on the world only, before the first-person hand is drawn (hand stays sharp). */
    @Inject(method = "renderWorld", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/WorldRenderer;render(Lnet/minecraft/client/util/ObjectAllocator;Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lnet/minecraft/client/render/GameRenderer;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V",
            shift = At.Shift.AFTER), require = 0)
    private void pk$motionBlurWorld(RenderTickCounter counter, CallbackInfo ci) {
        MotionBlur.apply(this.client, false);
    }

    /** Colour filter, then motion blur (when it includes the hand), on the world image: before the HUD and menus. */
    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/GameRenderer;renderWorld(Lnet/minecraft/client/render/RenderTickCounter;)V",
            shift = At.Shift.AFTER), require = 0)
    private void pk$colorFilter(RenderTickCounter counter, boolean tick, CallbackInfo ci) {
        ColorFilterRenderer.apply(this.client, this.pool);
        MotionBlur.apply(this.client, true);
    }

    /** Every menu's background blur: PK's clean Kawase blur instead of the vanilla box blur (setting). */
    @Inject(method = "renderBlur", at = @At("HEAD"), cancellable = true, require = 0)
    private void pk$menuBlur(CallbackInfo ci) {
        if (PkBlur.replaceVanilla(this.client.options.getMenuBackgroundBlurrinessValue())) ci.cancel();
    }
}
