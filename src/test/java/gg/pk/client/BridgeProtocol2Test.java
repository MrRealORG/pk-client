package gg.pk.client;

import com.google.gson.JsonObject;
import gg.pk.client.bridge.BridgeMessages;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Bridge protocol 2 (docs/BRIDGE.md §4–5.2): pk.profile, pk.players, client.settings, client side.
 * OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
class BridgeProtocol2Test {
    private static String png64() {
        ByteBuffer b = ByteBuffer.allocate(33);
        b.put(new byte[]{(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 0, 0, 0, 13, 'I', 'H', 'D', 'R'});
        b.putInt(64).putInt(64).put(new byte[]{8, 6, 0, 0, 0});
        return Base64.getEncoder().encodeToString(b.array());
    }

    @Test
    void helloSaysProtocolTwo() {
        assertEquals(2, BridgeMessages.PROTOCOL_VERSION);
        assertEquals(2, BridgeMessages.hello("t", "0.5.1", "1.21.4").get("protocol").getAsInt());
    }

    @Test
    void parsesPkProfileFromTheDocExample() {
        var p = BridgeMessages.pkProfile(BridgeMessages.parse("{\"type\":\"pk.profile\",\"signedIn\":true,\"pkUsername\":\"MRReal_01121\","
                + "\"role\":\"owner\",\"level\":7,\"seasonLevel\":3,\"badges\":[\"badge:founder\",\"\",5],"
                + "\"skinUrl\":\"https://pk-api.pklauncher.workers.dev/v1/u/MRReal_01121/skin\",\"skinPng\":\"" + png64() + "\",\"slim\":false,"
                + "\"mcUuid\":\"069a79f444e94726a5befca90e38aaf5\",\"session\":\"SECRET\","
                + "\"party\":[{\"pkUsername\":\"XoRX05\",\"mcUuid\":\"853c80ef3c3749fdaa49938b674adae6\",\"mcName\":\"XoRX\",\"role\":\"member\",\"leader\":true},"
                + "{\"pkUsername\":\"\",\"mcUuid\":\"bad\"}]}"));
        assertTrue(p.signedIn());
        assertEquals("MRReal_01121", p.pkUsername());
        assertEquals("owner", p.role());
        assertEquals(7, p.level());
        assertEquals(3, p.seasonLevel());
        assertEquals(List.of("founder", "5"), p.badges());
        assertNotNull(p.skinPng());
        assertEquals(UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5"), p.mcUuid());
        assertEquals(1, p.party().size(), "a member without name or valid UUID is dropped");
        assertTrue(p.party().get(0).leader());
        assertEquals("XoRX", p.party().get(0).mcName());
        assertFalse(p.toString().contains("SECRET"), "unknown fields (sessions) are never kept");
    }

    @Test
    void pkProfileSignedOutAndBadValues() {
        assertFalse(BridgeMessages.pkProfile(BridgeMessages.parse("{\"type\":\"pk.profile\",\"signedIn\":false}")).signedIn());
        assertFalse(BridgeMessages.pkProfile(BridgeMessages.parse("{\"type\":\"pk.profile.changed\",\"signedIn\":true}")).signedIn(),
                "no PK name = signed out");
        var p = BridgeMessages.pkProfile(BridgeMessages.parse("{\"type\":\"pk.profile\",\"signedIn\":true,\"pkUsername\":\"A\","
                + "\"role\":\"SUPERUSER\",\"level\":-3,\"seasonLevel\":2000000,\"skinPng\":\"bm90IGEgcG5n\"}"));
        assertEquals("member", p.role(), "unknown roles are plain members");
        assertNull(p.level());
        assertNull(p.seasonLevel());
        assertNull(p.skinPng(), "a skinPng that fails the PNG checks is dropped");
    }

    @Test
    void parsesPkPlayersKeepingPublicFields() {
        StringBuilder sb = new StringBuilder("{\"type\":\"pk.players\",\"id\":\"c9\",\"players\":[");
        sb.append("{\"uuid\":\"853C80EF-3C37-49FD-AA49-938B674ADAE6\",\"pkUsername\":\"Ayyan\",\"role\":\"moderator\",\"level\":12,\"skinUrl\":\"https://x.example/s.png\",\"slim\":true,\"email\":\"x@y\"},");
        sb.append("{\"uuid\":\"nope\",\"pkUsername\":\"Bad\"},{\"uuid\":\"4566e69fc90748ee8d71d7ba5aa00d20\"}]}");
        var ans = BridgeMessages.pkPlayers(BridgeMessages.parse(sb.toString()));
        assertEquals("c9", ans.id());
        assertEquals(1, ans.players().size());
        var pl = ans.players().get(0);
        assertEquals(UUID.fromString("853c80ef-3c37-49fd-aa49-938b674adae6"), pl.uuid());
        assertEquals("mod", pl.role());
        assertEquals(12, pl.level());
        assertTrue(pl.slim());
        assertFalse(pl.toString().contains("x@y"));
    }

    @Test
    void clientSettingsLimits() {
        var ok = BridgeMessages.clientSettings(BridgeMessages.parse("{\"type\":\"client.settings\",\"settings\":{\"version\":1,\"preset\":\"pvp\","
                + "\"modules\":{\"fps_counter\":{\"enabled\":true}}}}"));
        assertNotNull(ok);
        assertEquals("pvp", ok.get("preset").getAsString());
        assertNull(BridgeMessages.clientSettings(BridgeMessages.parse("{\"type\":\"client.settings\",\"settings\":[1]}")));
        JsonObject big = new JsonObject();
        big.addProperty("blob", "x".repeat(70_000));
        JsonObject msg = new JsonObject();
        msg.addProperty("type", "client.settings");
        msg.add("settings", big);
        assertNull(BridgeMessages.clientSettings(msg), "over 64 KiB is refused");
        assertNull(BridgeMessages.clientSettingsSet(big));
        JsonObject set = BridgeMessages.clientSettingsSet(ok);
        assertEquals("client.settings.set", set.get("type").getAsString());
        assertEquals("pvp", set.getAsJsonObject("settings").get("preset").getAsString());
    }

    @Test
    void playersLookupBuilder() {
        var m = BridgeMessages.playersLookup("c1", List.of("853C80EF-3C37-49FD-AA49-938B674ADAE6", "853c80ef3c3749fdaa49938b674adae6", "bad"));
        assertEquals("pk.players.lookup", m.get("type").getAsString());
        assertEquals("c1", m.get("id").getAsString());
        assertEquals(1, m.getAsJsonArray("uuids").size(), "deduped, invalid dropped, undashed lowercase");
        assertEquals("853c80ef3c3749fdaa49938b674adae6", m.getAsJsonArray("uuids").get(0).getAsString());
        List<String> many = new ArrayList<>();
        for (int i = 0; i < 101; i++) many.add(String.format("%032x", i + 1));
        assertNull(BridgeMessages.playersLookup("c2", many), "never more than 100");
        assertNull(BridgeMessages.playersLookup("c3", List.of("bad")));
        assertNull(BridgeMessages.playersLookup("c4", List.of()));
    }

    @Test
    void uuidHelpersRoundTrip() {
        UUID u = UUID.randomUUID();
        assertEquals(u, BridgeMessages.uuid(BridgeMessages.undashed(u)));
        assertEquals(u, BridgeMessages.uuid(u.toString()));
        assertNull(BridgeMessages.uuid("069a79f444e94726a5befca90e38aaf"));
        assertEquals(32, BridgeMessages.undashed(new UUID(0, 1)).length());
    }
}
