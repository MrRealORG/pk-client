package gg.pk.client.pk;

/** Duck interface on PlayerEntityRenderState: the PK view of the player being drawn (or null). */
public interface PkRenderState {
    PkSocial.View pk$view();

    void pk$setView(PkSocial.View view);

    /** PK cosmetics this player wears (slot -> cosmetic id), or an empty map. Set in updateRenderState. */
    java.util.Map<String, String> pk$cosmetics();

    void pk$setCosmetics(java.util.Map<String, String> slots);

    /** Emote this player is playing (id) and for how long (seconds), or null. Set in updateRenderState. */
    String pk$emote();

    float pk$emoteTime();

    void pk$setEmote(String id, float seconds);
}
