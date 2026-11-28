package gg.pk.client.bridge;

import com.google.gson.JsonObject;
import gg.pk.client.pk.PkLookup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End to end against tools/pk_bridge_mock.py (protocol 2): real WebSocket, real token checks.
 * Skipped when python3 with the "websockets" package isn't installed (CI installs it).
 * OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
class MockBridgeIntegrationTest {
    private static final String TOKEN = "it-" + UUID.randomUUID().toString().replace("-", "");
    private Process mock;
    private int port;
    private final BlockingQueue<String> mockOut = new LinkedBlockingQueue<>();
    private PkBridge bridge;

    private final BlockingQueue<BridgeMessages.HelloOk> hellos = new LinkedBlockingQueue<>();
    private final BlockingQueue<BridgeMessages.PkProfile> profiles = new LinkedBlockingQueue<>();
    private final BlockingQueue<BridgeMessages.PkPlayers> players = new LinkedBlockingQueue<>();
    private final BlockingQueue<JsonObject> settings = new LinkedBlockingQueue<>();
    private final BlockingQueue<BridgeMessages.ErrorMsg> errors = new LinkedBlockingQueue<>();
    private final BlockingQueue<PkBridge.State> states = new LinkedBlockingQueue<>();
    private final BlockingQueue<Long> coins = new LinkedBlockingQueue<>();

    @BeforeEach
    void startMock() throws Exception {
        File script = new File("tools/pk_bridge_mock.py");
        Assumptions.assumeTrue(script.isFile(), "mock script not found");
        Assumptions.assumeTrue(pythonHasWebsockets(), "python3 + websockets not installed");
        mock = new ProcessBuilder("python3", script.getPath(), "--port", "0", "--token", TOKEN, "--no-console")
                .redirectErrorStream(true).start();
        Thread reader = new Thread(() -> {
            try (BufferedReader r = new BufferedReader(new InputStreamReader(mock.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) mockOut.add(line);
            } catch (Exception ignored) {
            }
        }, "mock-out");
        reader.setDaemon(true);
        reader.start();
        Pattern p = Pattern.compile("-Dpk\\.bridge\\.port=(\\d+)");
        long until = System.currentTimeMillis() + 15_000;
        while (port == 0 && System.currentTimeMillis() < until) {
            String line = mockOut.poll(500, TimeUnit.MILLISECONDS);
            if (line == null) continue;
            Matcher m = p.matcher(line);
            if (m.find()) port = Integer.parseInt(m.group(1));
        }
        assertTrue(port > 0, "mock did not start");
    }

    @AfterEach
    void stop() {
        if (bridge != null) bridge.close();
        if (mock != null) mock.destroyForcibly();
    }

    private PkBridge connect(String token) {
        PkBridge b = new PkBridge(Runnable::run, new PkBridge.Listener() {
            public void onTheme(BridgeMessages.Theme theme) {}
            public void onNews(List<BridgeMessages.NewsItem> items) {}
            public void onQuickJoin(List<BridgeMessages.QuickJoin> servers) {}
            public void onState(PkBridge.State state) { states.add(state); }
            public void onSkin(BridgeMessages.Skin skin) {}
            public void onCoins(long balance) { coins.add(balance); }
            @Override public void onHello(BridgeMessages.HelloOk hello) { hellos.add(hello); }
            @Override public void onPkProfile(BridgeMessages.PkProfile profile) { profiles.add(profile); }
            @Override public void onPkPlayers(BridgeMessages.PkPlayers p) { players.add(p); }
            @Override public void onClientSettings(JsonObject s) { settings.add(s); }
            @Override public void onError(BridgeMessages.ErrorMsg e) { errors.add(e); }
        }, "it", "1.21.4");
        Properties props = new Properties();
        props.setProperty("pk.bridge.port", String.valueOf(port));
        props.setProperty("pk.bridge.token", token);
        b.start(props, Map.of());
        return b;
    }

    private String awaitMockLine(String contains, long ms) throws InterruptedException {
        long until = System.currentTimeMillis() + ms;
        while (System.currentTimeMillis() < until) {
            String line = mockOut.poll(200, TimeUnit.MILLISECONDS);
            if (line != null && line.contains(contains)) return line;
        }
        return null;
    }

    @Test
    void protocolTwoEndToEnd() throws Exception {
        bridge = connect(TOKEN);
        BridgeMessages.HelloOk hello = hellos.poll(5, TimeUnit.SECONDS);
        assertNotNull(hello, "hello.ok within 5 s");
        assertEquals(2, hello.protocol());
        assertTrue(hello.has("pk.profile") && hello.has("pk.players") && hello.has("client.settings"));
        assertEquals(PkBridge.Status.CONNECTED, bridge.status());
        assertNotNull(awaitMockLine("(protocol 2)", 3_000), "mock saw a protocol 2 hello");

        // first requests after hello.ok
        BridgeMessages.PkProfile p = profiles.poll(3, TimeUnit.SECONDS);
        assertNotNull(p);
        assertTrue(p.signedIn());
        assertEquals("owner", p.role());
        assertEquals(2, p.party().size());
        assertEquals(250L, coins.poll(3, TimeUnit.SECONDS));
        JsonObject s = settings.poll(3, TimeUnit.SECONDS);
        assertNotNull(s, "client.settings pushed on connect / answered to client.settings.get");
        assertEquals("pvp", s.get("preset").getAsString());

        // pk.players.lookup through the real batching class
        PkLookup lookup = new PkLookup(bridge::lookupPlayers);
        UUID ayyan = BridgeMessages.uuid("853c80ef3c3749fdaa49938b674adae6");
        UUID stranger = BridgeMessages.uuid("00000000000000000000000000000abc");
        lookup.want(ayyan, 0);
        lookup.want(stranger, 0);
        assertTrue(lookup.tick(0));
        BridgeMessages.PkPlayers ans = players.poll(3, TimeUnit.SECONDS);
        assertNotNull(ans);
        assertNotNull(ans.id());
        lookup.onPlayers(ans, 1);
        assertEquals("Ayyan_PK", lookup.get(ayyan).pkUsername());
        assertEquals("mod", lookup.get(ayyan).role());
        assertNull(lookup.get(stranger));
        assertTrue(lookup.known(stranger));
        assertNotNull(awaitMockLine("pk.players.lookup 2 uuids", 2_000));

        // client.settings.set goes out, is not echoed back to us
        settings.clear();
        JsonObject mine = new JsonObject();
        mine.addProperty("version", 1);
        mine.addProperty("preset", "max_fps");
        assertTrue(bridge.sendClientSettings(mine));
        String line = awaitMockLine("client.settings.set", 3_000);
        assertNotNull(line);
        assertTrue(line.contains("max_fps"));
        assertNull(settings.poll(700, TimeUnit.MILLISECONDS), "no echo to the sender");

        // launcher closes -> OFFLINE, retries
        states.clear();
        mock.destroyForcibly().waitFor(5, TimeUnit.SECONDS);
        PkBridge.State st;
        do { st = states.poll(5, TimeUnit.SECONDS); } while (st != null && st != PkBridge.State.DISCONNECTED);
        assertEquals(PkBridge.State.DISCONNECTED, st);
        assertEquals(PkBridge.Status.OFFLINE, bridge.status());
        assertNull(bridge.lookupPlayers(List.of("853c80ef3c3749fdaa49938b674adae6")), "no lookups while offline");
    }

    @Test
    void wrongTokenNeverConnects() throws Exception {
        bridge = connect("wrong-token");
        assertNull(hellos.poll(2, TimeUnit.SECONDS));
        assertEquals(PkBridge.Status.OFFLINE, bridge.status());
    }

    private static boolean pythonHasWebsockets() {
        try {
            Process pr = new ProcessBuilder("python3", "-c", "import websockets.asyncio.server").redirectErrorStream(true).start();
            return pr.waitFor(10, TimeUnit.SECONDS) && pr.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }
}
