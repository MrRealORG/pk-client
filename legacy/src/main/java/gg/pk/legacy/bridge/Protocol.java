package gg.pk.legacy.bridge;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * PK Launcher bridge messages (docs/BRIDGE.md, protocol 2), written for Java 8 and the old Gson (2.2.4) that
 * Minecraft 1.8.9 ships: no records, no JsonParser.parseString, no JsonArray.add(String), no keySet().
 * Same wire format as the 1.21 client's BridgeMessages. Pure Java, unit-tested.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class Protocol {
    private Protocol() {}

    public static final int PROTOCOL_VERSION = 2;
    public static final int MAX_LOOKUP_UUIDS = 100;
    public static final int MAX_SETTINGS_BYTES = 64 * 1024;
    public static final int MAX_SKIN_PNG_BYTES = 256 * 1024;
    public static final String MINECRAFT = "1.8.9";

    /** Requests sent right after hello.ok, same order as the 1.21 client. */
    public static final String[] INITIAL_REQUESTS = {"profile.get", "pk.profile.get", "theme.get", "coins.get",
            "news.list", "quickjoin.list", "client.settings.get", "skin.get"};

    private static final AtomicLong IDS = new AtomicLong();

    public static String nextId() { return "c" + IDS.incrementAndGet(); }

    // ------------------------------------------------------------------ parsing

    /** The message as an object with a string "type", or null. */
    public static JsonObject parse(String raw) {
        if (raw == null) return null;
        try {
            JsonElement e = new JsonParser().parse(raw);
            if (e == null || !e.isJsonObject()) return null;
            JsonObject o = e.getAsJsonObject();
            JsonElement t = o.get("type");
            if (t == null || !t.isJsonPrimitive() || !t.getAsJsonPrimitive().isString()) return null;
            return o;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    public static String type(JsonObject o) { return o.get("type").getAsString(); }

    public static String str(JsonObject o, String k) {
        if (o == null) return null;
        JsonElement e = o.get(k);
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isString() ? e.getAsString() : null;
    }

    public static boolean bool(JsonObject o, String k) {
        if (o == null) return false;
        JsonElement e = o.get(k);
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean() && e.getAsBoolean();
    }

    public static Integer integer(JsonObject o, String k) {
        if (o == null) return null;
        JsonElement e = o.get(k);
        if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) return null;
        double d = e.getAsDouble();
        if (Double.isNaN(d) || d < -1_000_000_000d || d > 1_000_000_000d) return null;
        return (int) d;
    }

    public static JsonObject obj(JsonObject o, String k) {
        if (o == null) return null;
        JsonElement e = o.get(k);
        return e != null && e.isJsonObject() ? e.getAsJsonObject() : null;
    }

    public static JsonArray arr(JsonObject o, String k) {
        if (o == null) return null;
        JsonElement e = o.get(k);
        return e != null && e.isJsonArray() ? e.getAsJsonArray() : null;
    }

    public static String limit(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }

    public static boolean isBlank(String s) { return s == null || s.trim().isEmpty(); }

    public static boolean isUuid(String s) {
        if (s == null) return false;
        String u = s.replace("-", "");
        if (u.length() != 32) return false;
        for (int i = 0; i < 32; i++) if (Character.digit(u.charAt(i), 16) < 0) return false;
        return true;
    }

    public static String undashed(String s) { return s.replace("-", "").toLowerCase(Locale.ROOT); }

    /** "#RRGGBB" → 0xRRGGBB, or null. */
    public static Integer hex(String s) {
        if (s == null || !s.matches("#[0-9a-fA-F]{6}")) return null;
        return Integer.parseInt(s.substring(1), 16);
    }

    /** hello.ok features (each ≤ 32 chars). */
    public static Set<String> features(JsonObject helloOk) {
        Set<String> out = new HashSet<String>();
        JsonArray a = arr(helloOk, "features");
        if (a != null) for (JsonElement e : a) if (e.isJsonPrimitive()) out.add(limit(e.getAsString(), 32));
        return Collections.unmodifiableSet(out);
    }

    /** Launcher theme accent as 0xRRGGBB, or null. */
    public static Integer themeAccent(JsonObject theme) {
        JsonObject t = obj(theme, "tokens");
        return t == null ? null : hex(str(t, "accent"));
    }

    /** One saved launcher account. */
    public static final class Account {
        public final String uuid, name, type;
        public final boolean active;
        public Account(String uuid, String name, String type, boolean active) {
            this.uuid = uuid; this.name = name; this.type = type; this.active = active;
        }
    }

    /** account.list → at most 20 accounts with a valid UUID and a name. */
    public static List<Account> accounts(JsonObject o) {
        List<Account> out = new ArrayList<Account>();
        JsonArray a = arr(o, "accounts");
        if (a == null) return out;
        for (JsonElement e : a) {
            if (!e.isJsonObject()) continue;
            JsonObject x = e.getAsJsonObject();
            String uuid = str(x, "uuid"), name = str(x, "name");
            if (!isUuid(uuid) || isBlank(name)) continue;
            out.add(new Account(undashed(uuid), limit(name, 16), limit(str(x, "type"), 16), bool(x, "active")));
            if (out.size() >= 20) break;
        }
        return out;
    }

    /** pk.profile summary for the menu. */
    public static final class PkProfile {
        public static final PkProfile SIGNED_OUT = new PkProfile(false, null, null, null);
        public final boolean signedIn;
        public final String pkUsername, role;
        public final Integer level;
        public PkProfile(boolean signedIn, String pkUsername, String role, Integer level) {
            this.signedIn = signedIn; this.pkUsername = pkUsername; this.role = role; this.level = level;
        }
    }

    public static PkProfile pkProfile(JsonObject o) {
        if (o == null || !bool(o, "signedIn")) return PkProfile.SIGNED_OUT;
        String name = str(o, "pkUsername");
        if (isBlank(name)) return PkProfile.SIGNED_OUT;
        Integer lvl = integer(o, "level");
        if (lvl != null && (lvl < 0 || lvl > 1_000_000)) lvl = null;
        return new PkProfile(true, limit(name, 32), role(str(o, "role")), lvl);
    }

    /** Known PK roles; anything else is "member". */
    public static String role(String r) {
        if (r == null) return "member";
        String l = r.toLowerCase(Locale.ROOT);
        if (l.equals("owner") || l.equals("admin") || l.equals("mod") || l.equals("creator")) return l;
        return "member";
    }

    /** Skin PNG bytes from skin / skin.changed (base64 or data URL), or null. */
    public static byte[] skinPng(JsonObject o) {
        String s = str(o, "png");
        if (s == null) return null;
        int comma = s.startsWith("data:") ? s.indexOf(',') : -1;
        if (comma >= 0) s = s.substring(comma + 1);
        try {
            byte[] b = Base64.getDecoder().decode(s.trim());
            return checkSkinPng(b) == null ? b : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Null when the PNG is a 64×64 or 64×32 skin under 256 KiB, else the launcher's error code. */
    public static String checkSkinPng(byte[] png) {
        if (png == null || png.length == 0) return "missing_png";
        if (png.length > MAX_SKIN_PNG_BYTES) return "too_big";
        if (png.length < 24 || (png[0] & 0xFF) != 0x89 || png[1] != 'P' || png[2] != 'N' || png[3] != 'G') return "not_png";
        int w = ((png[16] & 0xFF) << 24) | ((png[17] & 0xFF) << 16) | ((png[18] & 0xFF) << 8) | (png[19] & 0xFF);
        int h = ((png[20] & 0xFF) << 24) | ((png[21] & 0xFF) << 16) | ((png[22] & 0xFF) << 8) | (png[23] & 0xFF);
        if (w != 64 || (h != 64 && h != 32)) return "bad_size";
        return null;
    }

    // ------------------------------------------------------------------ building

    public static JsonObject simple(String type) {
        JsonObject o = new JsonObject();
        o.addProperty("type", type);
        return o;
    }

    public static JsonObject hello(String token, String clientVersion) {
        JsonObject o = simple("hello");
        o.addProperty("token", token);
        o.addProperty("client", "pk-client");
        o.addProperty("version", clientVersion);
        o.addProperty("minecraft", MINECRAFT);
        o.addProperty("protocol", PROTOCOL_VERSION);
        return o;
    }

    public static JsonObject skinApply(String id, byte[] png, boolean slim) {
        JsonObject o = simple("skin.apply");
        o.addProperty("id", id);
        o.addProperty("png", Base64.getEncoder().encodeToString(png));
        o.addProperty("slim", slim);
        return o;
    }

    public static JsonObject accountSwitch(String id, String uuid) {
        JsonObject o = simple("account.switch");
        o.addProperty("id", id);
        o.addProperty("uuid", uuid);
        return o;
    }

    /** game.status; {@code ping} -1 = unknown. */
    public static JsonObject gameStatus(String server, int fps, String screen, int ping) {
        JsonObject o = simple("game.status");
        if (!isBlank(server)) o.addProperty("server", limit(server, 255));
        if (fps >= 0) o.addProperty("fps", fps);
        if (screen != null) o.addProperty("screen", limit(screen, 32));
        if (ping >= 0) o.addProperty("ping", Math.min(ping, 60000));
        return o;
    }

    /** pk.players.lookup for 1-100 valid UUIDs (deduped, undashed), else null. */
    public static JsonObject playersLookup(String id, Collection<String> uuids) {
        if (uuids == null || uuids.isEmpty() || uuids.size() > MAX_LOOKUP_UUIDS) return null;
        Set<String> seen = new LinkedHashSet<String>();
        for (String u : uuids) if (isUuid(u)) seen.add(undashed(u));
        if (seen.isEmpty()) return null;
        JsonArray a = new JsonArray();
        for (String u : seen) a.add(new JsonPrimitive(u));
        JsonObject o = simple("pk.players.lookup");
        o.addProperty("id", id);
        o.add("uuids", a);
        return o;
    }

    /** client.settings.set, or null when missing or over 64 KiB. */
    public static JsonObject clientSettingsSet(JsonObject settings) {
        if (settings == null) return null;
        String text = settings.toString();
        if (text.getBytes(StandardCharsets.UTF_8).length > MAX_SETTINGS_BYTES) return null;
        JsonObject o = simple("client.settings.set");
        o.add("settings", new JsonParser().parse(text));
        return o;
    }

    /** Deep copy (old Gson has no deepCopy()). */
    public static JsonObject copy(JsonObject o) {
        return o == null ? null : new JsonParser().parse(o.toString()).getAsJsonObject();
    }
}
