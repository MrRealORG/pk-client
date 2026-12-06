package gg.pk.legacy.mixin;

import gg.pk.legacy.mods.Features;
import gg.pk.legacy.mods.WaypointRender;
import gg.pk.legacy.render.Effects;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Shadow private MinecraftClient client;

    /** Zoom: lowers the FOV while the zoom key is held. */
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void pk$zoom(float tickDelta, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        if (changingFov) cir.setReturnValue(Features.applyZoom(cir.getReturnValueF()));   // world only, not the hand
    }

    /** Fullbright: the lightmap reads a high gamma (the saved option is untouched). */
    @Redirect(method = "updateLightmap", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/option/GameOptions;gamma:F"))
    private float pk$gamma(GameOptions o) { return Features.fullbright() ? 16f : o.gamma; }

    /** Mouse look: freelook turns only the camera; zoom slows turning so aiming feels the same. */
    @Redirect(method = "render(FJ)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/player/ClientPlayerEntity;increaseTransforms(FF)V"))
    private void pk$turn(ClientPlayerEntity p, float dx, float dy) {
        if (Features.freelook()) { Features.freelookTurn(dx, dy); return; }
        float k = Features.sensitivityScale();
        p.increaseTransforms(dx * k, dy * k);
    }

    private float pk$yaw, pk$pitch, pk$prevYaw, pk$prevPitch;
    private boolean pk$swapped;

    @Inject(method = "transformCamera", at = @At("HEAD"))
    private void pk$camHead(float tickDelta, CallbackInfo ci) {
        Entity e = client.getCameraEntity();
        if (!Features.freelook() || e == null) return;
        pk$yaw = e.yaw; pk$pitch = e.pitch; pk$prevYaw = e.prevYaw; pk$prevPitch = e.prevPitch;
        e.yaw = e.prevYaw = Features.camYaw();
        e.pitch = e.prevPitch = Features.camPitch();
        pk$swapped = true;
    }

    @Inject(method = "transformCamera", at = @At("RETURN"))
    private void pk$camTail(float tickDelta, CallbackInfo ci) {
        if (!pk$swapped) return;
        Entity e = client.getCameraEntity();
        if (e != null) { e.yaw = pk$yaw; e.pitch = pk$pitch; e.prevYaw = pk$prevYaw; e.prevPitch = pk$prevPitch; }
        pk$swapped = false;
    }

    /** Waypoints, drawn in the world just before the hand. */
    @Inject(method = "renderWorld(IFJ)V", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/render/GameRenderer;renderHand:Z", ordinal = 0))
    private void pk$waypoints(int pass, float tickDelta, long limit, CallbackInfo ci) { WaypointRender.render(tickDelta); }

    /** Motion blur: after the world (and vanilla shaders), before the HUD. */
    @Inject(method = "render(FJ)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/hud/InGameHud;render(F)V"))
    private void pk$motionBlur(float tickDelta, long nanos, CallbackInfo ci) { Effects.renderMotionBlur(); }

    /** PK menu blur: right before the open screen draws. */
    @Inject(method = "render(FJ)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screen/Screen;render(IIF)V"))
    private void pk$menuBlur(float tickDelta, long nanos, CallbackInfo ci) { Effects.renderMenuBlur(tickDelta); }
}
