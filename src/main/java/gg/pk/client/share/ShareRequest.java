package gg.pk.client.share;

import com.google.gson.JsonObject;

/**
 * Screenshot share over the launcher bridge (docs/BRIDGE.md §11). The game sends the file's absolute path on this
 * computer; PK Launcher (127.0.0.1 only, same user) copies it into its own gallery / Studio and answers. No pixels
 * travel over the socket and nothing leaves the computer unless the player shares it from the launcher.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class ShareRequest {
    private ShareRequest() {}

    public static final String FEATURE = "screenshot.share";
    public static final String TYPE = "screenshot.share";
    public static final String RESULT = "screenshot.share.result";
    /** Biggest file we offer (the launcher may refuse smaller ones). */
    public static final long MAX_BYTES = 40L * 1024 * 1024;

    public static JsonObject build(String id, String absPath, String fileName, long bytes, int width, int height,
                                   String mcVersion, String server) {
        JsonObject o = new JsonObject();
        o.addProperty("type", TYPE);
        o.addProperty("id", id);
        o.addProperty("path", absPath);
        o.addProperty("name", fileName);
        o.addProperty("bytes", bytes);
        if (width > 0) o.addProperty("width", width);
        if (height > 0) o.addProperty("height", height);
        if (mcVersion != null) o.addProperty("mcVersion", mcVersion);
        if (server != null && !server.isBlank()) o.addProperty("server", server);
        return o;
    }

    /** Only real PNG screenshots, of a sane size, by a plain file name. Null = fine, else the reason in plain words. */
    public static String check(String fileName, long bytes) {
        if (fileName == null || !fileName.toLowerCase(java.util.Locale.ROOT).endsWith(".png")) return "Only PNG screenshots can be shared.";
        if (fileName.contains("/") || fileName.contains("\\") || fileName.contains("..")) return "That file name isn't allowed.";
        if (bytes <= 0) return "That screenshot is empty.";
        if (bytes > MAX_BYTES) return "That screenshot is too big to share.";
        return null;
    }

    public record Result(String id, boolean ok, String message, String url) {}

    public static Result parse(JsonObject o) {
        String id = str(o, "id");
        boolean ok = o.has("ok") && o.get("ok").isJsonPrimitive() && o.get("ok").getAsBoolean();
        String msg = str(o, "message");
        if (msg == null || msg.isBlank()) msg = ok ? "Sent to PK Launcher." : "PK Launcher couldn't take it.";
        if (msg.length() > 120) msg = msg.substring(0, 120);
        String url = str(o, "url");
        if (url != null && !url.startsWith("https://")) url = null;
        return new Result(id, ok, msg, url);
    }

    private static String str(JsonObject o, String k) {
        return o.has(k) && o.get(k).isJsonPrimitive() ? o.get(k).getAsString() : null;
    }
}
