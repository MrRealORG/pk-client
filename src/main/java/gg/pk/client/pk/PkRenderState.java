package gg.pk.client.pk;

/** Duck interface on PlayerEntityRenderState: the PK view of the player being drawn (or null). */
public interface PkRenderState {
    PkSocial.View pk$view();

    void pk$setView(PkSocial.View view);
}
