package gg.pk.client.mixin;

import gg.pk.client.pk.PkRenderState;
import gg.pk.client.pk.PkSocial;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** PK badge line above PK players' nametags (bridge protocol 2). */
@Mixin(PlayerEntityRenderer.class)
public class PlayerEntityRendererPkMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/client/network/AbstractClientPlayerEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V",
            at = @At("TAIL"))
    private void pk$view(AbstractClientPlayerEntity player, PlayerEntityRenderState state, float tickDelta, CallbackInfo ci) {
        ((PkRenderState) state).pk$setView(PkSocial.view(player.getUuid()));
        ((PkRenderState) state).pk$setCosmetics(gg.pk.client.cosmetics.CosmeticState.forPlayer(player));
        // Totem pop counter on the vanilla nametag (only where vanilla already shows the name).
        Text pops = gg.pk.client.mods.Totems.suffix(player.getUuid());
        if (pops != null && state.displayName != null) state.displayName = state.displayName.copy().append(pops);
        // v4: emotes (look only) and streamer mode (your own nametag shows your alias)
        var em = gg.pk.client.emotes.EmoteState.get(player.getUuid());
        ((PkRenderState) state).pk$setEmote(em == null ? null : em.id(), em == null ? 0f : em.seconds(System.currentTimeMillis()));
        if (state.displayName != null && gg.pk.client.streamer.StreamerText.hideName()) state.displayName = gg.pk.client.streamer.StreamerText.scrub(state.displayName);
    }

    @Inject(method = "renderLabelIfPresent(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/text/Text;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
            at = @At("TAIL"))
    private void pk$badge(PlayerEntityRenderState state, Text text, MatrixStack matrices, VertexConsumerProvider vcp, int light, CallbackInfo ci) {
        PkSocial.View v = ((PkRenderState) state).pk$view();
        if (v != null) PkSocial.drawNametag(state, v, matrices, vcp, light);
    }
}
