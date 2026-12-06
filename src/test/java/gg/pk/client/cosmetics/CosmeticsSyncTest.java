package gg.pk.client.cosmetics;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gg.pk.client.bridge.BridgeMessages;
import gg.pk.client.pk.PkLookup;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Cosmetics sync (PK Launcher feat/cosmetics-sync): other players' colours on pk.players, faster re-lookup. */
class CosmeticsSyncTest {

    @Test
    void pkPlayersCarryCosmeticColours() {
        JsonObject o = JsonParser.parseString("{\"type\":\"pk.players\",\"players\":["
                + "{\"uuid\":\"069a79f444e94726a5befca90e38aaf5\",\"pkUsername\":\"A\",\"cosmetics\":{\"back\":\"voxel_wings\",\"head\":\"top_hat\"},"
                + "\"cosmeticColor\":\"#7C83F7\",\"cosmeticColors\":{\"back\":\"#ff0000\",\"wings\":\"#000000\",\"head\":\"nope\",\"pet\":\"#00ff00aa\"}},"
                + "{\"uuid\":\"169a79f444e94726a5befca90e38aaf5\",\"pkUsername\":\"B\",\"cosmeticColor\":7}]}").getAsJsonObject();
        BridgeMessages.PkPlayers p = BridgeMessages.pkPlayers(o);
        BridgeMessages.PkPlayer a = p.players().get(0);
        assertEquals(0xFF7C83F7, a.cosmeticColor());
        assertEquals(Map.of("back", 0xFFFF0000), a.cosmeticColors());           // unknown slot / bad colours dropped
        BridgeMessages.PkPlayer b = p.players().get(1);
        assertNull(b.cosmeticColor());
        assertTrue(b.cosmeticColors().isEmpty());
        // old constructors still work (older launchers send no colours)
        assertNull(new BridgeMessages.PkPlayer(UUID.randomUUID(), "C", "member", 1, null, false).cosmeticColor());
    }

    @Test
    void wornSetPicksSlotColourThenPlayerColourThenFallback() {
        CosmeticState.Worn w = new CosmeticState.Worn(Map.of("back", "voxel_wings", "head", "top_hat"), 0xFF123456, Map.of("back", 0xFFFF0000));
        assertEquals("voxel_wings", w.get("back"));
        assertEquals(2, w.size());
        assertEquals(0xFFFF0000, w.color("back", 0xFF7C83F7));
        assertEquals(0xFF123456, w.color("head", 0xFF7C83F7));
        assertEquals(0xFF7C83F7, new CosmeticState.Worn(Map.of("pet", "cube_buddy"), null, null).color("pet", 0xFF7C83F7));
        assertThrows(UnsupportedOperationException.class, () -> w.put("pet", "cube_buddy"));
    }

    @Test
    void pkPlayersAreAskedAgainAfterTwoMinutesNonPlayersAfterTen() {
        List<List<String>> sent = new java.util.ArrayList<>();
        PkLookup lookup = new PkLookup(uuids -> { sent.add(List.copyOf(uuids)); return "r" + sent.size(); });
        UUID pk = UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5");
        UUID vanilla = UUID.fromString("169a79f4-44e9-4726-a5be-fca90e38aaf5");
        lookup.want(pk, 0);
        lookup.want(vanilla, 0);
        lookup.tick(0);
        assertEquals(1, sent.size());
        lookup.onPlayers(new BridgeMessages.PkPlayers("r1", List.of(new BridgeMessages.PkPlayer(pk, "A", "member", 1, null, false))), 10);
        lookup.want(pk, 10 + PkLookup.HIT_TTL_MS);
        lookup.want(vanilla, 10 + PkLookup.HIT_TTL_MS);
        assertEquals(1, lookup.wantedCount(), "only the PK player is asked again after 2 minutes");
        assertTrue(PkLookup.HIT_TTL_MS < PkLookup.TTL_MS);
    }
}
