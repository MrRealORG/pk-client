package gg.pk.client.mixin;

import gg.pk.client.mods.Freelook;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Freelook: while the key is held the camera turns, the player does not. */
@Mixin(Camera.class)
public abstract class FreelookMixin {
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void pk$freelook(BlockView area, Entity focused, boolean thirdPerson, boolean inverted, float tickDelta, CallbackInfo ci) {
        if (focused == MinecraftClient.getInstance().player && Freelook.active()) setRotation(Freelook.yaw(), Freelook.pitch());
    }
}
