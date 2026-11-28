package gg.pk.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import gg.pk.client.pk.PkSocial;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Party members' outline colour. */
@Mixin(Entity.class)
public class PartyOutlineColorPkMixin {
    @ModifyReturnValue(method = "getTeamColorValue", at = @At("RETURN"))
    private int pk$partyColor(int original) {
        Object self = this;
        if (self instanceof PlayerEntity p && PkSocial.outlined(p.getUuid())) return PkSocial.PARTY_COLOR;
        return original;
    }
}
