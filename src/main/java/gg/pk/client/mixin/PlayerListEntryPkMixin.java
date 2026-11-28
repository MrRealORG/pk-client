package gg.pk.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.authlib.GameProfile;
import gg.pk.client.pk.PkSkins;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.SkinTextures;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** PK skins: the player model and the tab-list head both read their skin here. Vanilla on any problem. */
@Mixin(PlayerListEntry.class)
public class PlayerListEntryPkMixin {
    @Shadow @Final private GameProfile profile;

    @ModifyReturnValue(method = "getSkinTextures", at = @At("RETURN"))
    private SkinTextures pk$skin(SkinTextures original) {
        return PkSkins.apply(profile.getId(), original);
    }
}
