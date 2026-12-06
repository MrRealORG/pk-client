package gg.pk.client.emotes;

import com.google.gson.JsonObject;

import java.util.UUID;

/**
 * Emote sharing through PK Launcher (pure message building/parsing, unit-tested).
 * game -> launcher: {@code emote.play {emote}} when the launcher's hello lists feature {@code emotes};
 * launcher -> game: {@code emote.played {uuid, emote}} for PK players on the same server.
 * Without that feature emotes are local only (you see your own, nobody else does).
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class EmoteSync {
    private EmoteSync() {}

    public static final String FEATURE = "emotes";
    public static final String PLAY = "emote.play";
    public static final String PLAYED = "emote.played";

    public static JsonObject play(String emote, String server) {
        JsonObject m = new JsonObject();
        m.addProperty("type", PLAY);
        m.addProperty("emote", emote);
        if (server != null && !server.isBlank()) m.addProperty("server", server);
        return m;
    }

    public record Played(UUID player, String emote) {}

    /** Null when the message is broken or names an unknown emote (never trust the wire). */
    public static Played parse(JsonObject o) {
        if (o == null || !o.has("uuid") || !o.has("emote")) return null;
        try {
            UUID id = UUID.fromString(o.get("uuid").getAsString());
            String e = o.get("emote").getAsString();
            if (Emotes.get(e) == null) return null;
            return new Played(id, e);
        } catch (RuntimeException ex) {
            return null;
        }
    }
}
