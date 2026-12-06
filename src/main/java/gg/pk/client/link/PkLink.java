package gg.pk.client.link;

import java.util.List;
import java.util.Objects;

/**
 * The small seam between the PK Menu / HUD / title screen (UI side) and the launcher bridge (networking side).
 * The UI only ever reads from here; the bridge (pkc-bridge-v2, protocol 2) installs real sources with the setters.
 * Until it does, every source answers "offline / unknown" and the UI says so plainly. No networking in this class,
 * and no Minecraft classes, so it is unit-testable. See docs/CLIENT.md, "UI ↔ bridge seam".
 *
 * OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class PkLink {
    private PkLink() {}

    /** Is PK Launcher connected right now? */
    @FunctionalInterface
    public interface BridgeStatus {
        boolean connected();
    }

    /** A player's PK profile as the launcher/backend reports it. {@code role} e.g. "Member", "VIP", "Staff", "Owner". */
    public record PkProfile(String name, String role, int level) {
        public PkProfile {
            name = name == null ? "" : name;
            role = role == null ? "" : role;
            level = Math.max(0, level);
        }
    }

    /** The signed-in PK profile, or null while unknown (offline, not signed in to PK, not yet received). */
    @FunctionalInterface
    public interface ProfileSource {
        PkProfile profile();
    }

    /**
     * Called (on the game thread) every time config/pk-client.json is saved. {@code json} is the full settings file
     * as written. The bridge forwards it with client.settings set (protocol 2); it must not block.
     */
    @FunctionalInterface
    public interface SettingsSync {
        void settingsChanged(String json);
    }

    /** One person in the PK Party, for the party HUD element and Party screen. */
    public record PartyMember(String name, boolean host, boolean speaking, boolean muted) {
        public PartyMember { name = name == null ? "" : name; }
    }

    /** Current PK Party members (yourself included), empty when not in a party. Must return a stable list, no I/O. */
    @FunctionalInterface
    public interface PartySource {
        List<PartyMember> members();
    }

    private static final BridgeStatus OFFLINE = () -> false;
    private static final ProfileSource NO_PROFILE = () -> null;
    private static final SettingsSync NO_SYNC = json -> {};
    private static final PartySource NO_PARTY = List::of;

    private static volatile BridgeStatus status = OFFLINE;
    private static volatile ProfileSource profile = NO_PROFILE;
    private static volatile SettingsSync sync = NO_SYNC;
    private static volatile PartySource party = NO_PARTY;

    public static void setBridgeStatus(BridgeStatus s) { status = s == null ? OFFLINE : s; }

    /** Installs a fallback status only when the bridge has not installed its own (init order safe). */
    public static void setBridgeStatusIfUnset(BridgeStatus s) { if (status == OFFLINE && s != null) status = s; }
    public static void setProfileSource(ProfileSource s) { profile = s == null ? NO_PROFILE : s; }
    public static void setSettingsSync(SettingsSync s) { sync = s == null ? NO_SYNC : s; }
    public static void setPartySource(PartySource s) { party = s == null ? NO_PARTY : s; }

    public static boolean connected() {
        try { return status.connected(); } catch (RuntimeException e) { return false; }
    }

    /** PK profile or null. Never throws. */
    public static PkProfile profile() {
        try { return profile.profile(); } catch (RuntimeException e) { return null; }
    }

    /** Party members, never null. */
    public static List<PartyMember> party() {
        try { return Objects.requireNonNullElse(party.members(), List.of()); } catch (RuntimeException e) { return List.of(); }
    }

    /** Fires the settings-sync hook; a failing hook never breaks saving. */
    public static void settingsChanged(String json) {
        try { sync.settingsChanged(json); } catch (RuntimeException ignored) { }
    }

    /** Plain words for the status chip. */
    public static String statusLabel() { return connected() ? "PK connected" : "Offline"; }
}
