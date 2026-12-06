package gg.pk.client.mixin;

import gg.pk.client.emotes.EmoteRender;
import gg.pk.client.pk.PkRenderState;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** PK emotes: after vanilla poses the player model, blend in the emote pose (look only). */
@Mixin(PlayerEntityModel.class)
public class PlayerEntityModelEmotePkMixin {
    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)V", at = @At("TAIL"), require = 0)
    private void pk$emote(PlayerEntityRenderState state, CallbackInfo ci) {
        String id = ((PkRenderState) state).pk$emote();
        if (id != null) EmoteRender.apply((PlayerEntityModel) (Object) this, id, ((PkRenderState) state).pk$emoteTime());
    }
}
