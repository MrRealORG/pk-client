package gg.pk.client.store;

import com.google.gson.JsonObject;

/**
 * In-game content store install through PK Launcher (pure message building/parsing, unit-tested).
 * game -> launcher: {@code content.install {id, projectId, kind, mcVersion, loader}} when the launcher's hello
 * lists feature {@code content.install}; launcher -> game: {@code content.install.result {id, ok, message,
 * restartRequired}}. Without the feature the game downloads from Modrinth itself (same version and loader
 * filter, SHA-512 checked) into this instance's folders.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class StoreBridge {
    private StoreBridge() {}

    public static final String FEATURE = "content.install";
    public static final String INSTALL = "content.install";
    public static final String RESULT = "content.install.result";

    /** kind: mod, resourcepack, shader. */
    public static JsonObject install(String id, String projectId, String kind, String mcVersion) {
        JsonObject m = new JsonObject();
        m.addProperty("type", INSTALL);
        m.addProperty("id", id);
        m.addProperty("projectId", projectId);
        m.addProperty("kind", kind);
        m.addProperty("mcVersion", mcVersion);
        if ("mod".equals(kind)) m.addProperty("loader", "fabric");
        return m;
    }

    public record Result(String id, boolean ok, String message, boolean restartRequired) {}

    public static Result parse(JsonObject o) {
        if (o == null) return null;
        String id = o.has("id") && o.get("id").isJsonPrimitive() ? o.get("id").getAsString() : null;
        boolean ok = o.has("ok") && o.get("ok").isJsonPrimitive() && o.get("ok").getAsBoolean();
        boolean restart = o.has("restartRequired") && o.get("restartRequired").isJsonPrimitive() && o.get("restartRequired").getAsBoolean();
        String msg = o.has("message") && o.get("message").isJsonPrimitive() ? o.get("message").getAsString() : null;
        if (msg == null || msg.isBlank()) msg = ok ? (restart ? "Installed, restart to use" : "Installed") : "PK Launcher couldn't install it";
        if (msg.length() > 80) msg = msg.substring(0, 80);
        return new Result(id, ok, msg, restart);
    }
}
