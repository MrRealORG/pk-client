package gg.pk.client.mixin;

import gg.pk.client.pk.PkRenderState;
import gg.pk.client.pk.PkSocial;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Carries the PK view of the player from updateRenderState to the nametag draw. */
@Mixin(PlayerEntityRenderState.class)
public class PlayerEntityRenderStatePkMixin implements PkRenderState {
    @Unique private PkSocial.View pk$view;

    @Override
    public PkSocial.View pk$view() { return pk$view; }

    @Override
    public void pk$setView(PkSocial.View view) { pk$view = view; }

    @Unique private java.util.Map<String, String> pk$cosmetics = java.util.Map.of();

    @Override
    public java.util.Map<String, String> pk$cosmetics() { return pk$cosmetics; }

    @Override
    public void pk$setCosmetics(java.util.Map<String, String> slots) { pk$cosmetics = slots == null ? java.util.Map.of() : slots; }

    @Unique private String pk$emote;
    @Unique private float pk$emoteTime;

    @Override
    public String pk$emote() { return pk$emote; }

    @Override
    public float pk$emoteTime() { return pk$emoteTime; }

    @Override
    public void pk$setEmote(String id, float seconds) { pk$emote = id; pk$emoteTime = seconds; }
}
