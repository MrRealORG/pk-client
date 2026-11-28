package gg.pk.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import gg.pk.client.pk.PkSocial;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Coloured outline around PK party members (only your party, can be turned off). */
@Mixin(MinecraftClient.class)
public class PartyOutlinePkMixin {
    @ModifyReturnValue(method = "hasOutline", at = @At("RETURN"))
    private boolean pk$party(boolean original, @Local(argsOnly = true) Entity entity) {
        return original || (entity instanceof PlayerEntity && PkSocial.outlined(entity.getUuid()));
    }
}
