package gg.pk.client;

import com.google.gson.JsonObject;
import gg.pk.client.bridge.BridgeMessages;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Bridge protocol 1 (docs/BRIDGE.md), client side.
 * OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
class BridgeProtocolTest {
    private static byte[] png(int w, int h) {
        ByteBuffer b = ByteBuffer.allocate(33);
        b.put(new byte[]{(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0, 0, 0, 13, 'I', 'H', 'D', 'R'});
        b.putInt(w).putInt(h).put(new byte[]{8, 6, 0, 0, 0});
        return b.array();
    }

    @Test
    void helloCarriesProtocolAndToken() {
        JsonObject h = BridgeMessages.hello("tok", "0.2.0", "1.21.4");
        assertEquals("hello", h.get("type").getAsString());
        assertEquals("pk-client", h.get("client").getAsString());
        assertEquals(BridgeMessages.PROTOCOL_VERSION, h.get("protocol").getAsInt());
        assertEquals("tok", h.get("token").getAsString());
    }

    @Test
    void parsesHelloOkFeatures() {
        var ok = BridgeMessages.helloOk(BridgeMessages.parse(
                "{\"type\":\"hello.ok\",\"protocol\":1,\"minProtocol\":1,\"launcherVersion\":\"1.4.0\",\"instanceId\":\"i1\",\"features\":[\"skin.apply\",\"account.switch\",5]}"));
        assertEquals(1, ok.protocol());
        assertEquals("1.4.0", ok.launcherVersion());
        assertTrue(ok.has("skin.apply"));
        assertFalse(ok.has("profile"));
        var old = BridgeMessages.helloOk(BridgeMessages.parse("{\"type\":\"hello.ok\"}"));
        assertEquals(1, old.protocol());
        assertTrue(old.features().isEmpty());
    }

    @Test
    void profileHasNoTokensAndOnlyMojangUrls() {
        var p = BridgeMessages.profile(BridgeMessages.parse("{\"type\":\"profile\",\"name\":\"Steve\",\"uuid\":\"069A79F4-44E9-4726-A5BE-FCA90E38AAF5\","
                + "\"accountType\":\"microsoft\",\"online\":true,\"skinUrl\":\"https://textures.minecraft.net/texture/abc\",\"slim\":true,"
                + "\"capeUrl\":\"https://evil.example/cape.png\",\"capes\":[{\"id\":\"c1\",\"name\":\"Migrator\",\"url\":\"http://textures.minecraft.net/texture/cape\",\"active\":true},"
                + "{\"id\":\"c2\",\"name\":\"Bad\",\"url\":\"https://evil.example/x.png\"}]}"));
        assertNotNull(p);
        assertEquals("069a79f444e94726a5befca90e38aaf5", p.uuid());
        assertTrue(p.slim());
        assertEquals("https://textures.minecraft.net/texture/abc", p.skinUrl());
        assertNull(p.capeUrl(), "cape URLs outside textures.minecraft.net are dropped");
        assertEquals(1, p.capes().size());
        assertEquals("Migrator", p.activeCapeName());
        assertNull(BridgeMessages.profile(BridgeMessages.parse("{\"type\":\"profile\",\"name\":\"x\",\"uuid\":\"nope\"}")));
    }

    @Test
    void accountsListIsValidatedAndCapped() {
        StringBuilder sb = new StringBuilder("{\"type\":\"account.list\",\"accounts\":[{\"uuid\":\"bad\",\"name\":\"x\"},");
        for (int i = 0; i < 30; i++) {
            sb.append(String.format("{\"uuid\":\"%032x\",\"name\":\"P%d\",\"type\":\"microsoft\",\"active\":%b}", i + 1, i, i == 0)).append(i < 29 ? "," : "");
        }
        var list = BridgeMessages.accounts(BridgeMessages.parse(sb.append("]}").toString()));
        assertEquals(20, list.size());
        assertTrue(list.get(0).active());
        assertEquals("P0", list.get(0).name());
    }

    @Test
    void resultsAndErrors() {
        var r = BridgeMessages.result(BridgeMessages.parse("{\"type\":\"account.switch.result\",\"id\":\"c7\",\"ok\":true,\"relaunchRequired\":true,\"name\":\"Alex\",\"message\":\"Switched\"}"));
        assertTrue(r.ok());
        assertTrue(r.relaunchRequired());
        assertEquals("c7", r.id());
        var bad = BridgeMessages.result(BridgeMessages.parse("{\"type\":\"skin.apply.result\",\"ok\":false,\"code\":\"skin_failed\"}"));
        assertFalse(bad.ok());
        assertEquals("Something went wrong.", bad.message());
        var e = BridgeMessages.error(BridgeMessages.parse("{\"type\":\"error\",\"id\":\"c2\",\"for\":\"skin.apply\",\"code\":\"bad_size\",\"message\":\"Skins must be 64×64 or 64×32 pixels.\"}"));
        assertEquals("skin.apply", e.forType());
        assertEquals("bad_size", e.code());
    }

    @Test
    void skinPngChecksMatchTheLauncher() {
        assertNull(BridgeMessages.checkSkinPng(png(64, 64)));
        assertNull(BridgeMessages.checkSkinPng(png(64, 32)));
        assertEquals("Skins must be 64×64 or 64×32 pixels.", BridgeMessages.checkSkinPng(png(128, 128)));
        assertEquals("That file isn't a PNG skin.", BridgeMessages.checkSkinPng("hello world, not a png!!".getBytes()));
        assertEquals("That file isn't a PNG skin.", BridgeMessages.checkSkinPng(new byte[0]));
        assertEquals("That skin file is too big.", BridgeMessages.checkSkinPng(new byte[BridgeMessages.MAX_SKIN_PNG_BYTES + 1]));
        JsonObject apply = BridgeMessages.skinApply("c1", png(64, 64), true);
        assertEquals("skin.apply", apply.get("type").getAsString());
        assertArrayEquals(png(64, 64), Base64.getDecoder().decode(apply.get("png").getAsString()));
        assertTrue(apply.get("slim").getAsBoolean());
    }

    @Test
    void skinChangedParsesLikeSkin() {
        String b64 = Base64.getEncoder().encodeToString(png(64, 64));
        var s = BridgeMessages.skin(BridgeMessages.parse("{\"type\":\"skin.changed\",\"png\":\"" + b64 + "\",\"slim\":false,\"name\":\"Steve\"}"));
        assertNotNull(s);
        assertEquals("Steve", s.name());
    }

    @Test
    void requestBuilders() {
        assertTrue(BridgeMessages.isUuid("069a79f444e94726a5befca90e38aaf5"));
        assertTrue(BridgeMessages.isUuid("069a79f4-44e9-4726-a5be-fca90e38aaf5"));
        assertFalse(BridgeMessages.isUuid("069a79f4-44e94726a5befca90e38aaf5"));
        assertFalse(BridgeMessages.isUuid(null));
        JsonObject sw = BridgeMessages.accountSwitch("c3", "069a79f444e94726a5befca90e38aaf5");
        assertEquals("account.switch", sw.get("type").getAsString());
        JsonObject st = BridgeMessages.gameStatus(null, 144, "world");
        assertFalse(st.has("server"));
        assertEquals(144, st.get("fps").getAsInt());
        assertNotEquals(BridgeMessages.nextId(), BridgeMessages.nextId());
    }

    @Test
    void partyStateParsesLatestSnapshotAndOverlayOptions() {
        String json = "{\"type\":\"party.state\",\"inParty\":true,\"size\":3,\"max\":5,"
                + "\"members\":[{\"name\":\"Ahmad\",\"host\":true,\"me\":true,\"speaking\":false,\"mic\":\"on\",\"deafened\":false,\"screen\":false},"
                + "{\"name\":\"Ayyan\",\"host\":false,\"me\":false,\"speaking\":true,\"mic\":\"on\",\"deafened\":false,\"screen\":false},"
                + "{\"name\":\"Rohxama\",\"host\":false,\"me\":false,\"speaking\":false,\"mic\":\"muted\",\"deafened\":false,\"screen\":true}],"
                + "\"you\":{\"inVoice\":true,\"muted\":false,\"deafened\":false,\"mode\":\"ptt\"},"
                + "\"chat\":[{\"name\":\"Ayyan\",\"body\":\"join bedwars?\",\"ts\":1795740664700}],"
                + "\"overlay\":{\"fps\":false,\"ping\":false,\"party\":true,\"chat\":false,\"corner\":\"br\"}}";
        var party = BridgeMessages.partyState(BridgeMessages.parse(json));
        assertTrue(party.inParty());
        assertEquals(3, party.size());
        assertEquals(5, party.max());
        assertEquals(3, party.members().size());
        assertTrue(party.members().get(1).speaking());
        assertTrue(party.members().get(2).muted());
        assertTrue(party.members().get(2).screen());
        assertTrue(party.you().pushToTalk());
        assertEquals(1, party.chat().size());
        assertEquals("Ayyan", party.chat().getFirst().name());
        assertEquals(1795740664700L, party.chat().getFirst().ts());
        assertFalse(party.overlay().fps());
        assertFalse(party.overlay().ping());
        assertFalse(party.overlay().chat());
        assertEquals("br", party.overlay().corner());
    }

    @Test
    void partyStateDropsMalformedEntriesAndBoundsItsLists() {
        String longName = "😀".repeat(48);
        String longBody = "😀".repeat(600);
        StringBuilder json = new StringBuilder("{\"type\":\"party.state\",\"inParty\":true,\"size\":100,\"max\":100,\"members\":[null,{\"name\":\" \"},{\"name\":\"Offline\",\"mic\":\"off\"},");
        for (int i = 0; i < 20; i++) {
            json.append("{\"name\":\"").append(longName).append(i).append("\",\"mic\":\"unknown\"}")
                    .append(i < 19 ? "," : "");
        }
        json.append("],\"chat\":[{\"name\":\"\",\"body\":\"skip\"},{\"name\":\"A\",\"body\":\" \"},");
        for (int i = 0; i < 24; i++) {
            json.append("{\"name\":\"Player\",\"body\":\"").append(longBody).append("\",\"ts\":-1}")
                    .append(i < 23 ? "," : "");
        }
        json.append("],\"you\":{\"mode\":\"bad\"},\"overlay\":{\"corner\":\"bad\"}}");

        var party = BridgeMessages.partyState(BridgeMessages.parse(json.toString()));
        assertEquals(64, party.max());
        assertEquals(64, party.size());
        assertEquals(5, party.members().size());
        assertTrue(party.members().getFirst().micOff());
        assertFalse(party.members().getFirst().muted());
        assertEquals(32, party.members().get(1).name().codePointCount(0, party.members().get(1).name().length()));
        assertFalse(party.members().get(1).muted());
        assertEquals(20, party.chat().size());
        assertEquals(500, party.chat().getFirst().body().codePointCount(0, party.chat().getFirst().body().length()));
        assertTrue(party.chat().getFirst().body().endsWith("…"));
        assertEquals(0, party.chat().getFirst().ts());
        assertEquals("open", party.you().mode());
        assertTrue(party.overlay().fps());
        assertTrue(party.overlay().ping());
        assertTrue(party.overlay().party());
        assertTrue(party.overlay().chat());
        assertEquals("tl", party.overlay().corner());
        assertThrows(UnsupportedOperationException.class, () -> party.members().clear());
        assertThrows(UnsupportedOperationException.class, () -> party.chat().clear());
    }

    @Test
    void partyStateClearsPartyDataWhenNotInParty() {
        var party = BridgeMessages.partyState(BridgeMessages.parse(
                "{\"type\":\"party.state\",\"inParty\":false,\"size\":2,\"members\":[{\"name\":\"A\"}],"
                        + "\"chat\":[{\"name\":\"A\",\"body\":\"private\",\"ts\":1}]}"));
        assertFalse(party.inParty());
        assertEquals(0, party.size());
        assertTrue(party.members().isEmpty());
        assertTrue(party.chat().isEmpty());
    }

    @Test
    void partyRequestsOnlyAllowDocumentedActionsAndPlainTextChat() {
        for (String action : java.util.List.of("mute", "unmute", "toggle_mute", "deafen", "undeafen",
                "toggle_deafen", "ptt_down", "ptt_up", "mode_ptt", "mode_open")) {
            assertNotNull(BridgeMessages.voiceControl(action), action);
        }
        JsonObject voice = BridgeMessages.voiceControl("toggle_mute");
        assertEquals("voice.control", voice.get("type").getAsString());
        assertEquals("toggle_mute", voice.get("action").getAsString());
        assertNull(BridgeMessages.voiceControl("start_recording"));
        JsonObject chat = BridgeMessages.partyChat("  meet at spawn  ");
        assertEquals("party.chat", chat.get("type").getAsString());
        assertEquals("meet at spawn", chat.get("body").getAsString());
        assertNotNull(BridgeMessages.partyChat("x".repeat(500)));
        assertNotNull(BridgeMessages.partyChat("😀".repeat(500)));
        assertNull(BridgeMessages.partyChat("  "));
        assertNull(BridgeMessages.partyChat("x".repeat(501)));
        assertNull(BridgeMessages.partyChat("😀".repeat(501)));
        assertEquals(42, BridgeMessages.gameStatus(null, 120, "world", 42).get("ping").getAsInt());
        assertFalse(BridgeMessages.gameStatus(null, 120, "world", -1).has("ping"));
    }
}
