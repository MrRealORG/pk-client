package gg.pk.client.bridge;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import gg.pk.client.util.Colors;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Parsing of launcher → client messages. Pure Java so it can be unit-tested without Minecraft. */
public final class BridgeMessages {
    private BridgeMessages() {}

    public record Theme(Integer accent, Integer background, Integer panel, Integer text, Integer muted, Boolean reduceMotion) {}
    public record NewsItem(String title, String date) {}
    public record QuickJoin(String name, String address) {}
    /** Skin the launcher shows for the active account: PNG bytes (64x64 or 64x32), arm model and name. */
    public record Skin(byte[] png, boolean slim, String name) {}

    /** Returns the message type, or null when the text isn't a JSON object with a string "type". */
    public static JsonObject parse(String raw) {
        try {
            JsonElement e = JsonParser.parseString(raw);
            if (!e.isJsonObject()) return null;
            JsonObject o = e.getAsJsonObject();
            if (!o.has("type") || !o.get("type").isJsonPrimitive()) return null;
            return o;
        } catch (JsonParseException | IllegalStateException ex) {
            return null;
        }
    }

    public static String type(JsonObject o) { return o.get("type").getAsString(); }

    public static Theme theme(JsonObject o) {
        JsonObject t = obj(o, "tokens");
        if (t == null) t = o;
        Boolean reduce = null;
        if (o.has("reduceMotion") && o.get("reduceMotion").isJsonPrimitive() && o.get("reduceMotion").getAsJsonPrimitive().isBoolean()) {
            reduce = o.get("reduceMotion").getAsBoolean();
        }
        return new Theme(color(t, "accent"), color(t, "background"), color(t, "panel"), color(t, "text"), color(t, "muted"), reduce);
    }

    public static List<NewsItem> news(JsonObject o) {
        JsonArray arr = arr(o, "items");
        if (arr == null) return Collections.emptyList();
        List<NewsItem> out = new ArrayList<>();
        for (JsonElement e : arr) {
            if (!e.isJsonObject()) continue;
            String title = str(e.getAsJsonObject(), "title");
            if (title == null || title.isBlank()) continue;
            out.add(new NewsItem(limit(title, 120), limit(str(e.getAsJsonObject(), "date"), 24)));
            if (out.size() >= 10) break;
        }
        return out;
    }

    public static List<QuickJoin> quickJoin(JsonObject o) {
        JsonArray arr = arr(o, "servers");
        if (arr == null) return Collections.emptyList();
        List<QuickJoin> out = new ArrayList<>();
        for (JsonElement e : arr) {
            if (!e.isJsonObject()) continue;
            String addr = str(e.getAsJsonObject(), "address");
            if (addr == null || addr.isBlank() || addr.length() > 255) continue;
            String name = str(e.getAsJsonObject(), "name");
            out.add(new QuickJoin(limit(name == null || name.isBlank() ? addr : name, 48), addr.trim()));
            if (out.size() >= 8) break;
        }
        return out;
    }

    /** Parses {"type":"skin","png":"<base64>","slim":true,"name":"Steve"}. Returns null when the PNG is missing or too big. */
    public static Skin skin(JsonObject o) {
        String b64 = str(o, "png");
        if (b64 == null || b64.length() > 400_000) return null;
        byte[] png;
        try {
            png = java.util.Base64.getDecoder().decode(b64.replaceFirst("^data:image/png;base64,", "").trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
        if (png.length < 8 || (png[0] & 0xFF) != 0x89 || png[1] != 'P' || png[2] != 'N' || png[3] != 'G') return null;
        boolean slim = o.has("slim") && o.get("slim").isJsonPrimitive() && o.get("slim").getAsBoolean();
        String name = str(o, "name");
        return new Skin(png, slim, name == null ? null : limit(name, 16));
    }

    /** Parses {"type":"coins","balance":1240}. Returns null when missing or negative. */
    public static Long coins(JsonObject o) {
        if (!o.has("balance") || !o.get("balance").isJsonPrimitive() || !o.get("balance").getAsJsonPrimitive().isNumber()) return null;
        long v = o.get("balance").getAsLong();
        return v < 0 ? null : v;
    }

    private static Integer color(JsonObject o, String key) { return Colors.parseHex(str(o, key)); }

    private static String str(JsonObject o, String key) {
        if (o == null || !o.has(key)) return null;
        JsonElement e = o.get(key);
        return e.isJsonPrimitive() ? e.getAsString() : null;
    }

    private static JsonObject obj(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonObject() ? o.getAsJsonObject(key) : null;
    }

    private static JsonArray arr(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonArray() ? o.getAsJsonArray(key) : null;
    }

    private static String limit(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "\u2026";
    }
}
