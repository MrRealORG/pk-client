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
    public static final int PROTOCOL_VERSION = 2;
    /** Most UUIDs one pk.players.lookup may carry (docs/BRIDGE.md §4). */
    public static final int MAX_LOOKUP_UUIDS = 100;
    /** Biggest client.settings object either side accepts (docs/BRIDGE.md §2). */
    public static final int MAX_SETTINGS_BYTES = 64 * 1024;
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

    /** One person in the launcher party (PK Party voice runs in PK Launcher; this is only for the overlay). */
    public record PartyMember(String name, boolean host, boolean me, boolean speaking, String mic, boolean deafened, boolean screen) {}
    public record PartyChat(String name, String body, long ts) {}
    /** party.state: who is in the party, who talks, your own voice state and which overlay parts to show. */
    public record PartyState(boolean inParty, int size, List<PartyMember> members, boolean inVoice, boolean muted,
                             boolean deafened, String mode, List<PartyChat> chat, boolean showParty, boolean showChat) {
        public static final PartyState NONE = new PartyState(false, 0, List.of(), false, false, false, "open", List.of(), true, true);
    }
    /** Voice actions PK Launcher accepts from the game (docs/BRIDGE.md §4). */
    public static final java.util.Set<String> VOICE_ACTIONS = java.util.Set.of("mute", "unmute", "toggle_mute", "deafen", "undeafen",
            "toggle_deafen", "ptt_down", "ptt_up", "mode_ptt", "mode_open");

    // ------------------------------------------------------------ protocol 2 records

    /** One member of the player's PK party, from pk.profile (§5.1). */
    public record PkPartyMember(String pkUsername, java.util.UUID mcUuid, String mcName, String role, boolean leader) {}

    /**
     * Who the player is on PK (pk.profile / pk.profile.changed, §5.1). Never carries a session or token.
     * {@code level}/{@code seasonLevel} are null when unknown; {@code skinPng} is null unless it passed the PNG checks.
     */
    public record PkProfile(boolean signedIn, String pkUsername, String role, Integer level, Integer seasonLevel,
                            List<String> badges, String skinUrl, byte[] skinPng, boolean slim, java.util.UUID mcUuid,
                            List<PkPartyMember> party) {
        public static final PkProfile SIGNED_OUT = new PkProfile(false, null, null, null, null, List.of(), null, null, false, null, List.of());
    }

    /**
     * One PK player from pk.players (public fields only). {@code cosmeticColor} is the player's default cosmetic
     * colour (opaque ARGB) or null (= PK indigo); {@code cosmeticColors} holds per-slot colours (slot -> ARGB).
     */
    public record PkPlayer(java.util.UUID uuid, String pkUsername, String role, Integer level, String skinUrl, boolean slim,
                           java.util.Map<String, String> cosmetics, Integer cosmeticColor,
                           java.util.Map<String, Integer> cosmeticColors) {
        public PkPlayer(java.util.UUID uuid, String pkUsername, String role, Integer level, String skinUrl, boolean slim) {
            this(uuid, pkUsername, role, level, skinUrl, slim, java.util.Map.of(), null, java.util.Map.of());
        }
        public PkPlayer(java.util.UUID uuid, String pkUsername, String role, Integer level, String skinUrl, boolean slim,
                        java.util.Map<String, String> cosmetics) {
            this(uuid, pkUsername, role, level, skinUrl, slim, cosmetics, null, java.util.Map.of());
        }
        public PkPlayer {
            cosmetics = cosmetics == null ? java.util.Map.of() : java.util.Map.copyOf(cosmetics);
            cosmeticColors = cosmeticColors == null ? java.util.Map.of() : java.util.Map.copyOf(cosmeticColors);
        }
    }

    /**
     * Optional {@code cosmetics} object on a pk.players entry ({slot: cosmeticId}, client v3). Raw strings only
     * (≤ 8 entries, ≤ 40 chars each); {@code gg.pk.client.cosmetics.Cosmetics.sanitize} keeps the known ones.
     */
    /**
     * Optional {@code cosmeticColors} object on a pk.players entry ({slot: "#rrggbb"}, cosmetics sync). Only
     * valid colours for the six known slot ids (≤ 8 entries); opaque ARGB values.
     */
    static java.util.Map<String, Integer> cosmeticColorsOf(JsonObject p) {
        JsonObject c = obj(p, "cosmeticColors");
        if (c == null) return java.util.Map.of();
        java.util.Map<String, Integer> out = new java.util.LinkedHashMap<>();
        for (var e : c.entrySet()) {
            if (out.size() >= 8) break;
            String slot = e.getKey().toLowerCase(java.util.Locale.ROOT);
            if (gg.pk.client.cosmetics.Cosmetics.Slot.byId(slot) == null) continue;
            JsonElement v = e.getValue();
            if (v == null || !v.isJsonPrimitive() || !v.getAsJsonPrimitive().isString()) continue;
            String hex = v.getAsString().trim();
            if (hex.length() > 7) continue;
            Integer argb = Colors.parseHex(hex);
            if (argb != null) out.put(slot, argb);
        }
        return out;
    }

    static java.util.Map<String, String> cosmeticsOf(JsonObject p) {
        JsonObject c = obj(p, "cosmetics");
        if (c == null) return java.util.Map.of();
        java.util.Map<String, String> out = new java.util.LinkedHashMap<>();
        for (var e : c.entrySet()) {
            if (out.size() >= 8) break;
            JsonElement v = e.getValue();
            if (v == null || !v.isJsonPrimitive() || !v.getAsJsonPrimitive().isString()) continue;
            String val = v.getAsString();
            if (e.getKey().length() <= 40 && val.length() <= 40) out.put(e.getKey(), val);
        }
        return out;
    }

    /** pk.players answer: the request id it echoes and the asked UUIDs that are PK players. */
    public record PkPlayers(String id, List<PkPlayer> players) {}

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

    // ------------------------------------------------------------ protocol 2 replies

    /** Parses pk.profile / pk.profile.changed. Never null: anything not signed in is {@link PkProfile#SIGNED_OUT}. */
    public static PkProfile pkProfile(JsonObject o) {
        if (o == null || !bool(o, "signedIn")) return PkProfile.SIGNED_OUT;
        String name = str(o, "pkUsername");
        if (name == null || name.isBlank()) return PkProfile.SIGNED_OUT;
        List<String> badges = new ArrayList<>();
        JsonArray b = arr(o, "badges");
        if (b != null) for (JsonElement e : b) {
            if (!e.isJsonPrimitive() || badges.size() >= 16) continue;
            String v = e.getAsString().replaceFirst("^badge:", "");
            if (!v.isBlank()) badges.add(limit(v, 32));
        }
        byte[] png = null;
        String b64 = str(o, "skinPng");
        if (b64 != null && b64.length() <= 400_000) {
            try {
                png = java.util.Base64.getDecoder().decode(b64.replaceFirst("^data:image/png;base64,", "").trim());
                if (checkSkinPng(png) != null) png = null;
            } catch (IllegalArgumentException e) {
                png = null;
            }
        }
        List<PkPartyMember> party = new ArrayList<>();
        JsonArray pa = arr(o, "party");
        if (pa != null) for (JsonElement e : pa) {
            if (!e.isJsonObject() || party.size() >= 8) continue;
            JsonObject m = e.getAsJsonObject();
            String pn = str(m, "pkUsername");
            java.util.UUID mu = uuid(str(m, "mcUuid"));
            if ((pn == null || pn.isBlank()) && mu == null) continue;
            String mcName = str(m, "mcName");
            party.add(new PkPartyMember(pn == null ? "" : limit(pn, 32), mu, mcName == null ? null : limit(mcName, 16),
                    role(str(m, "role")), bool(m, "leader")));
        }
        String skinUrl = str(o, "skinUrl");
        return new PkProfile(true, limit(name, 32), role(str(o, "role")), level(o, "level"), level(o, "seasonLevel"),
                List.copyOf(badges), skinUrl != null && skinUrl.length() <= 512 ? skinUrl : null, png, bool(o, "slim"),
                uuid(str(o, "mcUuid")), List.copyOf(party));
    }

    /** Parses pk.players. Entries without a valid UUID or PK name are dropped; at most {@link #MAX_LOOKUP_UUIDS}. */
    public static PkPlayers pkPlayers(JsonObject o) {
        List<PkPlayer> out = new ArrayList<>();
        JsonArray arr = arr(o, "players");
        if (arr != null) for (JsonElement e : arr) {
            if (!e.isJsonObject() || out.size() >= MAX_LOOKUP_UUIDS) continue;
            JsonObject p = e.getAsJsonObject();
            java.util.UUID u = uuid(str(p, "uuid"));
            String name = str(p, "pkUsername");
            if (u == null || name == null || name.isBlank()) continue;
            String skinUrl = str(p, "skinUrl");
            out.add(new PkPlayer(u, limit(name, 32), role(str(p, "role")), level(p, "level"),
                    skinUrl != null && skinUrl.length() <= 512 ? skinUrl : null, bool(p, "slim"), cosmeticsOf(p),
                    shortColor(p, "cosmeticColor"), cosmeticColorsOf(p)));
        }
        return new PkPlayers(str(o, "id"), List.copyOf(out));
    }

    /** The settings object of a client.settings message, or null when missing, not an object or over 64 KiB. */
    public static JsonObject clientSettings(JsonObject o) {
        JsonObject s = o == null ? null : obj(o, "settings");
        if (s == null || utf8Length(s.toString()) > MAX_SETTINGS_BYTES) return null;
        return s;
    }

    /** Known PK roles; anything else is "member". */
    public static String role(String r) {
        if (r == null) return "member";
        String v = r.trim().toLowerCase(java.util.Locale.ROOT);
        return switch (v) {
            case "owner", "admin", "mod", "creator", "member" -> v;
            case "moderator" -> "mod";
            default -> "member";
        };
    }

    /** Parses a dashed or undashed Minecraft UUID; null when invalid. */
    public static java.util.UUID uuid(String s) {
        if (!isUuid(s)) return null;
        String h = s.replace("-", "");
        try {
            return new java.util.UUID(Long.parseUnsignedLong(h.substring(0, 16), 16), Long.parseUnsignedLong(h.substring(16), 16));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Undashed lowercase form, as the bridge sends UUIDs. */
    public static String undashed(java.util.UUID u) {
        return String.format(java.util.Locale.ROOT, "%016x%016x", u.getMostSignificantBits(), u.getLeastSignificantBits());
    }

    private static Integer level(JsonObject o, String key) {
        if (o == null || !o.has(key) || !o.get(key).isJsonPrimitive() || !o.get(key).getAsJsonPrimitive().isNumber()) return null;
        double d = o.get(key).getAsDouble();
        if (d < 0 || d > 1_000_000 || d != Math.floor(d)) return null;
        return (int) d;
    }

    static int utf8Length(String s) {
        return s.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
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

    public static JsonObject gameStatus(String server, int fps, String screen) {
        return gameStatus(server, fps, screen, -1);
    }

    /** {@code ping} = round trip to the server in ms from the tab list, or -1 when unknown (singleplayer, menus). */
    public static JsonObject gameStatus(String server, int fps, String screen, int ping) {
        JsonObject o = simple("game.status");
        if (server != null && !server.isBlank()) o.addProperty("server", limit(server, 255));
        if (fps >= 0) o.addProperty("fps", fps);
        if (screen != null) o.addProperty("screen", limit(screen, 32));
        if (ping >= 0) o.addProperty("ping", Math.min(ping, 60_000));
        return o;
    }

    /** pk.players.lookup for 1–100 UUIDs (dashed or not), or null when none is valid or there are too many. */
    public static JsonObject playersLookup(String id, java.util.Collection<String> uuids) {
        if (uuids == null || uuids.isEmpty() || uuids.size() > MAX_LOOKUP_UUIDS) return null;
        JsonArray a = new JsonArray();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (String u : uuids) {
            if (!isUuid(u)) continue;
            String n = u.replace("-", "").toLowerCase(java.util.Locale.ROOT);
            if (seen.add(n)) a.add(n);
        }
        if (a.isEmpty()) return null;
        JsonObject o = simple("pk.players.lookup");
        o.addProperty("id", id);
        o.add("uuids", a);
        return o;
    }

    /** client.settings.set, or null when the object is missing or over 64 KiB. */
    public static JsonObject clientSettingsSet(JsonObject settings) {
        if (settings == null || utf8Length(settings.toString()) > MAX_SETTINGS_BYTES) return null;
        JsonObject o = simple("client.settings.set");
        o.add("settings", settings.deepCopy());
        return o;
    }

    /** voice.control, or null for an action the launcher doesn't know. */
    public static JsonObject voiceControl(String action) {
        if (action == null || !VOICE_ACTIONS.contains(action)) return null;
        JsonObject o = simple("voice.control");
        o.addProperty("action", action);
        return o;
    }

    /** party.chat, or null when empty / longer than 500 characters. */
    public static JsonObject partyChat(String body) {
        if (body == null) return null;
        String b = body.strip();
        if (b.isEmpty() || b.codePointCount(0, b.length()) > 500) return null;
        JsonObject o = simple("party.chat");
        o.addProperty("body", b);
        return o;
    }

    public static PartyState party(JsonObject o) {
        if (o == null || !bool(o, "inParty")) {
            JsonObject ov = o == null ? null : obj(o, "overlay");
            return new PartyState(false, 0, List.of(), false, false, false, "open", List.of(),
                    ov == null || !ov.has("party") || bool(ov, "party"), ov == null || !ov.has("chat") || bool(ov, "chat"));
        }
        List<PartyMember> members = new ArrayList<>();
        JsonArray ms = arr(o, "members");
        if (ms != null) for (JsonElement e : ms) {
            if (!e.isJsonObject() || members.size() >= 5) continue;
            JsonObject m = e.getAsJsonObject();
            String name = str(m, "name");
            if (name == null || name.isBlank()) continue;
            String mic = str(m, "mic");
            if (!"on".equals(mic) && !"muted".equals(mic)) mic = "off";
            members.add(new PartyMember(limit(name, 32), bool(m, "host"), bool(m, "me"), bool(m, "speaking"), mic, bool(m, "deafened"), bool(m, "screen")));
        }
        List<PartyChat> chat = new ArrayList<>();
        JsonArray cs = arr(o, "chat");
        if (cs != null) for (JsonElement e : cs) {
            if (!e.isJsonObject()) continue;
            JsonObject c = e.getAsJsonObject();
            String n = str(c, "name"), b = str(c, "body");
            if (n == null || b == null) continue;
            long ts = c.has("ts") && c.get("ts").isJsonPrimitive() && c.get("ts").getAsJsonPrimitive().isNumber() ? c.get("ts").getAsLong() : 0L;
            chat.add(new PartyChat(limit(n, 32), limit(b, 500), ts));
        }
        if (chat.size() > 5) chat = new ArrayList<>(chat.subList(chat.size() - 5, chat.size()));
        JsonObject you = obj(o, "you");
        JsonObject ov = obj(o, "overlay");
        String mode = you != null && "ptt".equals(str(you, "mode")) ? "ptt" : "open";
        return new PartyState(true, members.size(), Collections.unmodifiableList(members), bool(you, "inVoice"), bool(you, "muted"),
                bool(you, "deafened"), mode, Collections.unmodifiableList(chat),
                ov == null || !ov.has("party") || bool(ov, "party"), ov == null || !ov.has("chat") || bool(ov, "chat"));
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

    private static int intOr(JsonObject o, String key, int def) {
        if (o == null || !o.has(key) || !o.get(key).isJsonPrimitive() || !o.get(key).getAsJsonPrimitive().isNumber()) return def;
        return o.get(key).getAsInt();
    }

    private static Integer color(JsonObject o, String key) { return Colors.parseHex(str(o, key)); }

    /** A #rrggbb colour (≤ 7 chars) as opaque ARGB, or null. */
    private static Integer shortColor(JsonObject o, String key) {
        String v = str(o, key);
        return v == null || v.trim().length() > 7 ? null : Colors.parseHex(v);
    }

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
