package gg.pk.client.clip;

import com.google.gson.JsonObject;

/**
 * Quick replay clip: asks PK Launcher to save the last N seconds of its Studio replay buffer. Pure message
 * building and parsing (unit-tested). Protocol: game -> launcher {@code studio.clip {id, seconds, server?}};
 * launcher -> game {@code studio.clip.result {id, ok, message, file?}}. Only sent when the launcher's hello lists
 * the feature {@code studio.clip}.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class ClipRequest {
    private ClipRequest() {}

    public static final String FEATURE = "studio.clip";
    public static final String TYPE = "studio.clip";
    public static final String RESULT = "studio.clip.result";

    public static int clampSeconds(int s) { return Math.max(10, Math.min(120, s)); }

    public static JsonObject build(String id, int seconds, String server) {
        JsonObject m = new JsonObject();
        m.addProperty("type", TYPE);
        m.addProperty("id", id);
        m.addProperty("seconds", clampSeconds(seconds));
        if (server != null && !server.isBlank()) m.addProperty("server", server);
        return m;
    }

    public record Result(String id, boolean ok, String message, String file) {}

    public static Result parse(JsonObject o) {
        if (o == null) return new Result(null, false, "No answer from PK Launcher.", null);
        String id = str(o, "id");
        boolean ok = o.has("ok") && o.get("ok").isJsonPrimitive() && o.get("ok").getAsBoolean();
        String msg = str(o, "message");
        if (msg == null || msg.isBlank()) msg = ok ? "Clip saved in PK Studio." : "PK Studio couldn't save the clip.";
        if (msg.length() > 120) msg = msg.substring(0, 120);
        return new Result(id, ok, msg, str(o, "file"));
    }

    static String str(JsonObject o, String k) {
        return o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : null;
    }
}
