package gg.pk.client.bridge;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

/** Reconnect backoff, launch settings and the protocol-2 first requests. */
class PkBridgeTest {
    @Test
    void backoffDoublesFromHalfASecondToTen() {
        long b = PkBridge.MIN_BACKOFF_MS;
        long[] want = {1_000, 2_000, 4_000, 8_000, 10_000, 10_000};
        for (long w : want) { b = PkBridge.nextBackoff(b); assertEquals(w, b); }
        assertEquals(500, PkBridge.MIN_BACKOFF_MS);
        assertEquals(5_000, PkBridge.HELLO_TIMEOUT_MS);
    }

    @Test
    void asksForEverythingAfterHelloOk() {
        assertEquals(java.util.List.of("profile.get", "pk.profile.get", "theme.get", "coins.get", "news.list",
                "quickjoin.list", "client.settings.get", "skin.get"), PkBridge.INITIAL_REQUESTS);
    }

    @Test
    void notLaunchedByPkStaysOffline() {
        PkBridge b = new PkBridge(Runnable::run, new NoopListener(), "t", "1.21.4");
        b.start(new Properties(), Map.of());
        assertEquals(PkBridge.State.NOT_LAUNCHED_BY_PK, b.state());
        assertEquals(PkBridge.Status.OFFLINE, b.status());
        assertNull(b.lookupPlayers(java.util.List.of("853c80ef3c3749fdaa49938b674adae6")), "no lookups while offline");
        assertFalse(b.sendClientSettings(new com.google.gson.JsonObject()));
        b.close();
    }

    @Test
    void envIsTheFallbackForJvmProperties() {
        assertNull(PkBridge.parsePort("70000"));
        assertEquals(47800, PkBridge.parsePort(" 47800 "));
    }

    static class NoopListener implements PkBridge.Listener {
        public void onTheme(BridgeMessages.Theme theme) {}
        public void onNews(java.util.List<BridgeMessages.NewsItem> items) {}
        public void onQuickJoin(java.util.List<BridgeMessages.QuickJoin> servers) {}
        public void onState(PkBridge.State state) {}
        public void onSkin(BridgeMessages.Skin skin) {}
        public void onCoins(long balance) {}
    }
}
