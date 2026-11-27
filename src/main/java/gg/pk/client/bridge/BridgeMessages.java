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

/**
 * Parsing of launcher → client messages and building of client → launcher messages.
 * Pure Java so it can be unit-tested without Minecraft. Protocol: docs/BRIDGE.md.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class BridgeMessages {
    private BridgeMessages() {}

    /** Bridge protocol this client speaks (docs/BRIDGE.md §8). */
    public static final int PROTOCOL_VERSION = 1;
    /** Biggest skin PNG the launcher accepts. */
    public static final int MAX_SKIN_PNG_BYTES = 256 * 1024;

    /** Launcher's answer to hello: its protocol, version and the features it offers. */
    public record HelloOk(int protocol, int minProtocol, String launcherVersion, String instanceId, java.util.Set<String> features) {
        public boolean has(String feature) { return features.contains(feature); }
    }
    public record Cape(String id, String name, String url, boolean active) {}
    /** Public player profile from the launcher. Never carries tokens. */
    public record Profile(String name, String uuid, String accountType, boolean online, String skinUrl, boolean slim,
                          String capeUrl, List<Cape> capes) {
        public String activeCapeName() {
            for (Cape c : capes) if (c.active()) return c.name();
            return null;
        }
    }
    public record Account(String uuid, String name, String type, boolean active) {}
    /** skin.apply.result / account.switch.result. */
    public record Result(String id, boolean ok, String message, String code, boolean relaunchRequired, String name) {}
    public record ErrorMsg(String id, String forType, String code, String message) {}

    public record Theme(Integer accent, Integer background, Integer panel, Integer text, Integer muted, Boolean reduceMotion) {}
    public record NewsItem(String title, String date) {}
    public record QuickJoin(String name, String address) {}
    /** Skin the launcher shows for the active account: PNG bytes (64x64 or 64x32), arm model and name. */
    public record Skin(byte[] png, boolean slim, String name) {}

    /** A player visible in the launcher's current party. */
    public record PartyMember(String name, boolean host, boolean me, boolean speaking, String mic,
                              boolean deafened, boolean screen) {
        public boolean muted() { return "muted".equals(mic); }
        public boolean micOff() { return "off".equals(mic); }
    }
    /** Voice state for the local player. Voice audio itself stays in PK Launcher. */
    public record PartyYou(boolean inVoice, boolean muted, boolean deafened, String mode) {
        public boolean pushToTalk() { return "ptt".equals(mode); }
    }
    /** One launcher party-chat line; timestamps are Unix milliseconds. */
    public record PartyChat(String name, String body, long ts) {}
    /** Launcher preferences for the party HUD. */
    public record PartyOverlay(boolean fps, boolean ping, boolean party, boolean chat, String corner) {}
    /** Immutable latest party snapshot (the bridge is a state broadcast, not a delta stream). */
    public record PartyState(boolean inParty, int size, int max, List<PartyMember> members, PartyYou you,
                             List<PartyChat> chat, PartyOverlay overlay) {
        public PartyState {
            members = List.copyOf(members);
            chat = List.copyOf(chat);
        }
        public static PartyState empty() {
            return new PartyState(false, 0, 5, List.of(), new PartyYou(false, false, false, "open"), List.of(),
                    new PartyOverlay(true, true, true, true, "tl"));
        }
    }

    private static final java.util.Set<String> VOICE_ACTIONS = java.util.Set.of(
            "mute", "unmute", "toggle_mute", "deafen", "undeafen", "toggle_deafen",
            "ptt_down", "ptt_up", "mode_ptt", "mode_open");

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

    /** Parses the launcher's latest party snapshot, dropping malformed or overlong entries. */
    public static PartyState partyState(JsonObject o) {
        if (o == null) return PartyState.empty();
        boolean inParty = bool(o, "inParty");
        int max = Math.max(1, Math.min(64, intOr(o, "max", 5)));
        List<PartyMember> members = new ArrayList<>();
        JsonArray memberArray = arr(o, "members");
        if (inParty && memberArray != null) for (JsonElement e : memberArray) {
            if (!e.isJsonObject()) continue;
            JsonObject m = e.getAsJsonObject();
            String name = str(m, "name");
            if (name == null || name.isBlank()) continue;
            String mic = str(m, "mic");
            if (!"muted".equals(mic) && !"off".equals(mic) && !"on".equals(mic)) mic = "on";
            members.add(new PartyMember(limitCodePoints(name.trim(), 32), bool(m, "host"), bool(m, "me"), bool(m, "speaking"),
                    mic, bool(m, "deafened"), bool(m, "screen")));
            if (members.size() >= 5) break;
        }
        int size = inParty ? Math.max(0, Math.min(max, intOr(o, "size", members.size()))) : 0;

        JsonObject youJson = obj(o, "you");
        String mode = str(youJson, "mode");
        if (!"ptt".equals(mode)) mode = "open";
        PartyYou you = new PartyYou(bool(youJson, "inVoice"), bool(youJson, "muted"), bool(youJson, "deafened"), mode);

        List<PartyChat> chat = new ArrayList<>();
        JsonArray chatArray = arr(o, "chat");
        if (inParty && chatArray != null) for (JsonElement e : chatArray) {
            if (!e.isJsonObject()) continue;
            JsonObject line = e.getAsJsonObject();
            String name = str(line, "name"), body = str(line, "body");
            if (name == null || name.isBlank() || body == null || body.isBlank()) continue;
            chat.add(new PartyChat(limitCodePoints(name.trim(), 32), limitCodePoints(body.trim(), 500), Math.max(0, longOr(line, "ts", 0))));
            if (chat.size() >= 20) break;
        }

        JsonObject overlayJson = obj(o, "overlay");
        String corner = str(overlayJson, "corner");
        if (!"tr".equals(corner) && !"bl".equals(corner) && !"br".equals(corner)) corner = "tl";
        PartyOverlay overlay = new PartyOverlay(
                !overlayJsonHasBool(overlayJson, "fps") || bool(overlayJson, "fps"),
                !overlayJsonHasBool(overlayJson, "ping") || bool(overlayJson, "ping"),
                !overlayJsonHasBool(overlayJson, "party") || bool(overlayJson, "party"),
                !overlayJsonHasBool(overlayJson, "chat") || bool(overlayJson, "chat"), corner);
        return new PartyState(inParty, size, max, members, you, chat, overlay);
    }

    /** Only the documented launcher voice actions are ever sent across the bridge. */
    public static boolean isVoiceAction(String action) { return VOICE_ACTIONS.contains(action); }

    /** Party chat is plain text, 1–500 characters after trimming. */
    public static boolean validPartyChat(String body) {
        if (body == null) return false;
        String trimmed = body.trim();
        return !trimmed.isEmpty() && trimmed.codePointCount(0, trimmed.length()) <= 500;
    }

    // ------------------------------------------------------------ protocol 1 replies

    public static HelloOk helloOk(JsonObject o) {
        java.util.Set<String> features = new java.util.HashSet<>();
        JsonArray arr = arr(o, "features");
        if (arr != null) for (JsonElement e : arr) if (e.isJsonPrimitive()) features.add(limit(e.getAsString(), 32));
        return new HelloOk(intOr(o, "protocol", 1), intOr(o, "minProtocol", 1), limit(str(o, "launcherVersion"), 32),
                limit(str(o, "instanceId"), 64), java.util.Collections.unmodifiableSet(features));
    }

    /** Parses {"type":"profile",...}. Returns null without a name and a valid UUID. */
    public static Profile profile(JsonObject o) {
        String name = str(o, "name");
        String uuid = str(o, "uuid");
        if (name == null || name.isBlank() || !isUuid(uuid)) return null;
        List<Cape> capes = new ArrayList<>();
        JsonArray arr = arr(o, "capes");
        if (arr != null) for (JsonElement e : arr) {
            if (!e.isJsonObject()) continue;
            JsonObject c = e.getAsJsonObject();
            String url = str(c, "url");
            if (!isTextureUrl(url)) continue;
            capes.add(new Cape(limit(str(c, "id"), 64), limit(str(c, "name"), 32), url, bool(c, "active")));
            if (capes.size() >= 32) break;
        }
        String skinUrl = str(o, "skinUrl");
        String capeUrl = str(o, "capeUrl");
        return new Profile(limit(name, 16), uuid.replace("-", "").toLowerCase(java.util.Locale.ROOT), limit(str(o, "accountType"), 16),
                bool(o, "online"), isTextureUrl(skinUrl) ? skinUrl : null, bool(o, "slim"),
                isTextureUrl(capeUrl) ? capeUrl : null, List.copyOf(capes));
    }

    /** Parses {"type":"account.list","accounts":[...]} (max 20, entries without a UUID dropped). */
    public static List<Account> accounts(JsonObject o) {
        JsonArray arr = arr(o, "accounts");
        if (arr == null) return Collections.emptyList();
        List<Account> out = new ArrayList<>();
        for (JsonElement e : arr) {
            if (!e.isJsonObject()) continue;
            JsonObject a = e.getAsJsonObject();
            String uuid = str(a, "uuid");
            String name = str(a, "name");
            if (!isUuid(uuid) || name == null || name.isBlank()) continue;
            out.add(new Account(uuid.replace("-", "").toLowerCase(java.util.Locale.ROOT), limit(name, 16), limit(str(a, "type"), 16), bool(a, "active")));
            if (out.size() >= 20) break;
        }
        return out;
    }

    public static Result result(JsonObject o) {
        boolean ok = bool(o, "ok");
        String msg = str(o, "message");
        return new Result(str(o, "id"), ok, limit(msg == null ? (ok ? "Done." : "Something went wrong.") : msg, 160),
                str(o, "code"), bool(o, "relaunchRequired"), str(o, "name") == null ? null : limit(str(o, "name"), 16));
    }

    public static ErrorMsg error(JsonObject o) {
        String msg = str(o, "message");
        return new ErrorMsg(str(o, "id"), str(o, "for"), str(o, "code"), limit(msg == null ? "Something went wrong." : msg, 160));
    }

    // ------------------------------------------------------------ client -> launcher

    private static final java.util.concurrent.atomic.AtomicLong IDS = new java.util.concurrent.atomic.AtomicLong();

    /** A short request id; answers echo it. */
    public static String nextId() { return "c" + IDS.incrementAndGet(); }

    public static JsonObject simple(String type) {
        JsonObject o = new JsonObject();
        o.addProperty("type", type);
        return o;
    }

    public static JsonObject hello(String token, String clientVersion, String mcVersion) {
        JsonObject o = simple("hello");
        o.addProperty("token", token);
        o.addProperty("client", "pk-client");
        o.addProperty("version", clientVersion);
        o.addProperty("minecraft", mcVersion);
        o.addProperty("protocol", PROTOCOL_VERSION);
        return o;
    }

    /** skin.apply with the PNG as base64. Call {@link #checkSkinPng} first. */
    public static JsonObject skinApply(String id, byte[] png, boolean slim) {
        JsonObject o = simple("skin.apply");
        o.addProperty("id", id);
        o.addProperty("png", java.util.Base64.getEncoder().encodeToString(png));
        o.addProperty("slim", slim);
        return o;
    }

    public static JsonObject accountSwitch(String id, String uuid) {
        JsonObject o = simple("account.switch");
        o.addProperty("id", id);
        o.addProperty("uuid", uuid);
        return o;
    }

    public static JsonObject voiceControl(String action) {
        if (!isVoiceAction(action)) return null;
        JsonObject o = simple("voice.control");
        o.addProperty("action", action);
        return o;
    }

    public static JsonObject partyChat(String body) {
        if (!validPartyChat(body)) return null;
        JsonObject o = simple("party.chat");
        o.addProperty("body", body.trim());
        return o;
    }

    public static JsonObject gameStatus(String server, int fps, String screen) {
        return gameStatus(server, fps, screen, -1);
    }

    public static JsonObject gameStatus(String server, int fps, String screen, int ping) {
        JsonObject o = simple("game.status");
        if (server != null && !server.isBlank()) o.addProperty("server", limit(server, 255));
        if (fps >= 0) o.addProperty("fps", fps);
        if (screen != null) o.addProperty("screen", limit(screen, 32));
        if (ping >= 0) o.addProperty("ping", ping);
        return o;
    }

    /** Returns null when the PNG is a 64×64 or 64×32 skin the launcher accepts, else plain words why not. */
    public static String checkSkinPng(byte[] png) {
        if (png == null || png.length < 24) return "That file isn't a PNG skin.";
        if (png.length > MAX_SKIN_PNG_BYTES) return "That skin file is too big.";
        int[] magic = {0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        for (int i = 0; i < 8; i++) if ((png[i] & 0xFF) != magic[i]) return "That file isn't a PNG skin.";
        if (png[12] != 'I' || png[13] != 'H' || png[14] != 'D' || png[15] != 'R') return "That file isn't a PNG skin.";
        int w = readInt(png, 16), h = readInt(png, 20);
        if (w != 64 || (h != 64 && h != 32)) return "Skins must be 64×64 or 64×32 pixels.";
        return null;
    }

    public static boolean isUuid(String s) {
        if (s == null) return false;
        String hex = s.replace("-", "");
        int dashes = s.length() - hex.length();
        return hex.length() == 32 && (dashes == 0 || dashes == 4) && hex.chars().allMatch(c -> Character.digit(c, 16) >= 0);
    }

    /** Only Mojang's texture host is trusted for skin/cape URLs. */
    static boolean isTextureUrl(String url) {
        if (url == null) return false;
        try {
            java.net.URI u = java.net.URI.create(url);
            return ("https".equals(u.getScheme()) || "http".equals(u.getScheme())) && "textures.minecraft.net".equals(u.getHost());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static int readInt(byte[] b, int off) {
        return ((b[off] & 0xFF) << 24) | ((b[off + 1] & 0xFF) << 16) | ((b[off + 2] & 0xFF) << 8) | (b[off + 3] & 0xFF);
    }

    private static boolean bool(JsonObject o, String key) {
        return o != null && o.has(key) && o.get(key).isJsonPrimitive() && o.get(key).getAsJsonPrimitive().isBoolean() && o.get(key).getAsBoolean();
    }

    private static boolean overlayJsonHasBool(JsonObject o, String key) {
        return o != null && o.has(key) && o.get(key).isJsonPrimitive() && o.get(key).getAsJsonPrimitive().isBoolean();
    }

    private static int intOr(JsonObject o, String key, int def) {
        if (o == null || !o.has(key) || !o.get(key).isJsonPrimitive() || !o.get(key).getAsJsonPrimitive().isNumber()) return def;
        return o.get(key).getAsInt();
    }

    private static long longOr(JsonObject o, String key, long def) {
        if (o == null || !o.has(key) || !o.get(key).isJsonPrimitive() || !o.get(key).getAsJsonPrimitive().isNumber()) return def;
        try { return o.get(key).getAsLong(); } catch (NumberFormatException | UnsupportedOperationException e) { return def; }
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

    private static String limitCodePoints(String s, int max) {
        if (s == null) return "";
        int count = s.codePointCount(0, s.length());
        if (count <= max) return s;
        int end = s.offsetByCodePoints(0, max - 1);
        return s.substring(0, end) + "\u2026";
    }

    private static String limit(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "\u2026";
    }
}
