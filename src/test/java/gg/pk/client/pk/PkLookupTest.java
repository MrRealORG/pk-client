package gg.pk.client.pk;

import gg.pk.client.bridge.BridgeMessages;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PkLookupTest {
    private final List<List<String>> sent = new ArrayList<>();
    private boolean online = true;
    private final PkLookup lookup = new PkLookup(list -> {
        if (!online) return null;
        sent.add(List.copyOf(list));
        return "r" + sent.size();
    });

    private static UUID u(int i) { return new UUID(0x1234, i); }

    private static BridgeMessages.PkPlayer pk(int i) {
        return new BridgeMessages.PkPlayer(u(i), "P" + i, "member", i, null, false);
    }

    @Test
    void batchesAtMostOncePerFiveSecondsAndHundredUuids() {
        long t = 1_000_000;
        for (int i = 0; i < 150; i++) lookup.want(u(i), t);
        assertTrue(lookup.tick(t));
        assertEquals(1, sent.size());
        assertEquals(100, sent.get(0).size());
        assertEquals(BridgeMessages.undashed(u(0)), sent.get(0).get(0));
        assertFalse(lookup.tick(t + 1_000), "the next batch waits 5 s");
        assertFalse(lookup.tick(t + 4_999));
        assertTrue(lookup.tick(t + 5_000));
        assertEquals(50, sent.get(1).size());
        assertFalse(lookup.tick(t + 20_000), "nothing left to ask");
    }

    @Test
    void cachesHitsAndMissesForTenMinutes() {
        long t = 0;
        lookup.want(u(1), t);
        lookup.want(u(2), t);
        lookup.tick(t);
        lookup.onPlayers(new BridgeMessages.PkPlayers("r1", List.of(pk(1))), t + 50);
        assertEquals("P1", lookup.get(u(1)).pkUsername());
        assertNull(lookup.get(u(2)));
        assertTrue(lookup.known(u(2)), "misses are cached too");
        lookup.want(u(1), t + 60_000);
        lookup.want(u(2), t + 60_000);
        assertEquals(0, lookup.wantedCount(), "fresh answers are not asked again");
        lookup.want(u(1), t + 50 + PkLookup.TTL_MS);
        assertEquals(1, lookup.wantedCount(), "after 10 minutes it is asked again");
        assertEquals("P1", lookup.get(u(1)).pkUsername(), "the stale answer stays until the new one arrives");
    }

    @Test
    void ignoresAnswersItDidNotAskFor() {
        lookup.want(u(1), 0);
        lookup.tick(0);
        lookup.onPlayers(new BridgeMessages.PkPlayers("r1", List.of(pk(1), pk(9))), 10);
        assertNull(lookup.get(u(9)));
        lookup.onPlayers(new BridgeMessages.PkPlayers("zzz", List.of(pk(7))), 10);
        assertNull(lookup.get(u(7)));
    }

    @Test
    void offlineKeepsThemQueued() {
        online = false;
        lookup.want(u(1), 0);
        assertFalse(lookup.tick(0));
        assertEquals(1, lookup.wantedCount());
        online = true;
        assertTrue(lookup.tick(10));
        assertEquals(0, lookup.wantedCount());
        assertEquals(1, lookup.inflightCount());
        lookup.want(u(1), 20);
        assertEquals(0, lookup.wantedCount(), "an asked UUID is not queued twice");
        lookup.onOffline();
        assertEquals(1, lookup.wantedCount(), "launcher gone: pending UUIDs go back to the queue");
        assertEquals(0, lookup.inflightCount());
    }

    @Test
    void lookupFailedPausesThirtySeconds() {
        lookup.want(u(1), 0);
        lookup.tick(0);
        lookup.onFailed("r1", 100);
        assertEquals(1, lookup.wantedCount());
        assertFalse(lookup.tick(10_000));
        assertFalse(lookup.tick(100 + PkLookup.FAIL_RETRY_MS - 1));
        assertTrue(lookup.tick(100 + PkLookup.FAIL_RETRY_MS));
    }

    @Test
    void lostAnswersTimeOut() {
        lookup.want(u(1), 0);
        lookup.tick(0);
        lookup.tick(PkLookup.INFLIGHT_TIMEOUT_MS - 1);
        assertEquals(1, lookup.inflightCount());
        assertTrue(lookup.tick(PkLookup.INFLIGHT_TIMEOUT_MS), "freed after 30 s and asked again");
        assertEquals(2, sent.size());
    }

    @Test
    void revisionChangesOnAnswers() {
        int r = lookup.revision();
        lookup.want(u(1), 0);
        lookup.tick(0);
        lookup.onPlayers(new BridgeMessages.PkPlayers("r1", List.of()), 1);
        assertNotEquals(r, lookup.revision());
    }
}
