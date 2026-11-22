package gg.pk.client.mixin;

import gg.pk.client.splash.PkSplash;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.IntSupplier;

/** Mojang's loading screen with PK co-branding. Mojang's logo is always kept. */
@Mixin(SplashOverlay.class)
public abstract class SplashOverlayMixin {
    @Shadow @Final private boolean reloading;
    @Shadow private float progress;
    @Shadow private long reloadCompleteTime;
    @Shadow private long reloadStartTime;

    // No target parameters in the handler on purpose: SplashOverlay.init takes (MinecraftClient)
    // on 1.21/1.21.1 and (TextureManager) on 1.21.2+, so a typed handler can only match one era.
    // A parameter-less handler plus a runtime lookup works on every version.
    @Inject(method = "init", at = @At("TAIL"))
    private static void pk$registerTextures(CallbackInfo ci) {
        PkSplash.registerTextures(MinecraftClient.getInstance().getTextureManager());
    }

    /** Background: PK graphite (or the theme background) instead of Mojang red. */
    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Ljava/util/function/IntSupplier;getAsInt()I"), require = 0)
    private int pk$background(IntSupplier brand) {
        return PkSplash.active() ? PkSplash.background() : brand.getAsInt();
    }

    @Inject(method = "renderProgressBar", at = @At("HEAD"), cancellable = true, require = 0)
    private void pk$progressBar(DrawContext ctx, int minX, int minY, int maxX, int maxY, float opacity, CallbackInfo ci) {
        if (!PkSplash.active()) return;
        PkSplash.drawProgress(ctx, minX, minY, maxX, maxY, this.progress, opacity);
        ci.cancel();
    }

    @Inject(method = "render", at = @At("TAIL"), require = 0)
    private void pk$wordmark(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!PkSplash.active()) return;
        long now = Util.getMeasuringTimeMs();
        float f = this.reloadCompleteTime > -1L ? (now - this.reloadCompleteTime) / 1000.0F : -1.0F;
        float g = this.reloadStartTime > -1L ? (now - this.reloadStartTime) / 500.0F : -1.0F;
        float alpha;
        if (f >= 1.0F) alpha = 1.0F - MathHelper.clamp(f - 1.0F, 0.0F, 1.0F);
        else if (this.reloading) alpha = MathHelper.clamp(g, 0.0F, 1.0F);
        else alpha = 1.0F;
        PkSplash.drawWordmark(ctx, ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight(), alpha);
    }
}