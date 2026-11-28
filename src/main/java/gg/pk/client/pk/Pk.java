package gg.pk.client.pk;

import com.google.gson.JsonObject;
import gg.pk.client.PkClient;
import gg.pk.client.bridge.BridgeMessages;
import gg.pk.client.bridge.PkBridge;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * The small API the PK Menu / HUD calls for launcher data (bridge protocol 2). Game thread only.
 * <ul>
 *   <li>{@link #status()} — CONNECTED / OFFLINE for the menu chip.</li>
 *   <li>{@link #profile()} — your PK account (name, role, level, party), or signed out.</li>
 *   <li>{@link #party(int)} / {@link #partyCount()} — party HUD rows (name, distance, health).</li>
 *   <li>{@link #moduleChanged} / {@link #publishSettings} / {@link #onSettings} — client.settings sync.</li>
 *   <li>{@link #partyChat} — send a party chat line through the launcher.</li>
 * </ul>
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class Pk {
    private Pk() {}

    public static PkBridge.Status status() {
        PkBridge b = PkClient.bridge();
        return b == null ? PkBridge.Status.OFFLINE : b.status();
    }

    public static boolean connected() { return status() == PkBridge.Status.CONNECTED; }

    /** True when the launcher speaks protocol 2 features (PK profile, players, settings). */
    public static boolean hasPkFeatures() {
        PkBridge b = PkClient.bridge();
        return b != null && b.hasFeature("pk.profile");
    }

    public static BridgeMessages.PkProfile profile() { return PkSocial.profile(); }

    /** Your PK view (name, role, level) or null when signed out of PK. */
    public static PkSocial.View self() { return PkSocial.self(); }

    /** PK view of any player (null = not a PK player / not known yet). */
    public static PkSocial.View player(UUID uuid) { return PkSocial.view(uuid); }

    /** Changes whenever profile, players, skins or settings change: redraw when it differs. */
    public static int revision() { return PkSocial.revision(); }

    public static int partyCount() { return PkPartyHud.count(); }

    public static PkPartyHud.Member party(int i) { return PkPartyHud.get(i); }

    public static int partyRevision() { return PkPartyHud.revision(); }

    /** Sends a party chat line through PK Launcher (party.chat). False when it can't. */
    public static boolean partyChat(String body) {
        PkBridge b = PkClient.bridge();
        return b != null && b.partyChat(body);
    }

    /** A module toggled in game: merged into client.settings and sent to the launcher (debounced, no echo). */
    public static void moduleChanged(String moduleId, boolean enabled, JsonObject moduleSettings) {
        PkSettingsSync s = PkSocial.settings();
        if (s != null) s.moduleChanged(moduleId, enabled, moduleSettings, System.currentTimeMillis());
    }

    /** Publishes the whole settings object (docs/BRIDGE.md §5.2). False when it is over 64 KiB. */
    public static boolean publishSettings(JsonObject settings) {
        PkSettingsSync s = PkSocial.settings();
        return s != null && s.publish(settings, System.currentTimeMillis());
    }

    /** Latest shared settings object (a copy) or null. */
    public static JsonObject settings() {
        PkSettingsSync s = PkSocial.settings();
        return s == null ? null : s.current();
    }

    /** Called with every settings object the launcher sends. Apply it; don't publish back from inside. */
    public static void onSettings(Consumer<JsonObject> applier) {
        PkSettingsSync s = PkSocial.settings();
        if (s != null) s.addApplier(applier);
    }
}
