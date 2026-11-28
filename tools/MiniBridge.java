package gg.pk.client.bridge;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Minimal PK Launcher bridge client (protocol 2). Smallest thing that connects; the full version is PkBridge.java.
 * Only JDK + Gson (Minecraft already ships Gson). Network on a daemon thread; every message is handed to
 * {@code onMessage} through {@code gameThread} (pass {@code MinecraftClient.getInstance()::execute}).
 */
public final class MiniBridge {
    public static final int PROTOCOL = 2;

    private final Executor gameThread;
    private final Consumer<JsonObject> onMessage;
    private final String clientVersion, mcVersion;
    private final ScheduledExecutorService io = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "PK Bridge"); t.setDaemon(true); return t;
    });
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final AtomicBoolean reconnectPending = new AtomicBoolean();
    private volatile WebSocket ws;
    private volatile Set<String> features = Set.of();   // filled by hello.ok; empty = not connected
    private volatile boolean closed;
    private long backoffMs = 500;
    private int port;
    private String token;

    public MiniBridge(Executor gameThread, Consumer<JsonObject> onMessage, String clientVersion, String mcVersion) {
        this.gameThread = gameThread; this.onMessage = onMessage;
        this.clientVersion = clientVersion; this.mcVersion = mcVersion;
    }

    /** Returns false when the game was not started by PK Launcher (no port/token): run without the bridge. */
    public boolean start() {
        String p = first(System.getProperty("pk.bridge.port"), System.getenv("PK_BRIDGE_PORT"));
        String t = first(System.getProperty("pk.bridge.token"), System.getenv("PK_BRIDGE_TOKEN"));
        if (p == null || t == null) return false;
        try { port = Integer.parseInt(p); } catch (NumberFormatException e) { return false; }
        if (port <= 0 || port > 65535) return false;
        token = t;
        io.execute(this::connect);
        return true;
    }

    public boolean has(String feature) { return features.contains(feature); }

    /** Fire-and-forget; dropped silently when not connected. */
    public void send(JsonObject msg) {
        WebSocket s = ws;
        if (s == null) return;
        String text = msg.toString();
        io.execute(() -> s.sendText(text, true).exceptionally(e -> null).toCompletableFuture().join());
    }

    public static JsonObject msg(String type) { JsonObject o = new JsonObject(); o.addProperty("type", type); return o; }

    public void close() {
        closed = true;
        WebSocket s = ws;
        if (s != null) s.sendClose(WebSocket.NORMAL_CLOSURE, "game closing");
        io.shutdownNow();
    }

    private void connect() {
        if (closed) return;
        reconnectPending.set(false);
        URI uri = URI.create("ws://127.0.0.1:" + port + "/pk-client?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8));
        http.newWebSocketBuilder()                       // java.net.http never sends an Origin header: required
                .header("X-PK-Token", token)
                .connectTimeout(Duration.ofSeconds(3))
                .buildAsync(uri, new Listener())
                .whenComplete((s, err) -> { if (err != null) reconnect(); });
    }

    private void reconnect() {
        if (closed || !reconnectPending.compareAndSet(false, true)) return;
        ws = null; features = Set.of();
        long wait = backoffMs;
        backoffMs = Math.min(10_000, backoffMs * 2);   // 0.5 s, 1 s, 2 s ... 10 s
        io.schedule(this::connect, wait, TimeUnit.MILLISECONDS);
    }

    private void handle(String raw) {
        JsonObject o;
        try { o = JsonParser.parseString(raw).getAsJsonObject(); } catch (RuntimeException e) { return; }
        if (!o.has("type") || !o.get("type").isJsonPrimitive()) return;
        String type = o.get("type").getAsString();
        if (type.equals("hello.ok")) {
            Set<String> f = new HashSet<>();
            JsonArray arr = o.has("features") && o.get("features").isJsonArray() ? o.getAsJsonArray("features") : new JsonArray();
            arr.forEach(e -> f.add(e.getAsString()));
            features = Set.copyOf(f);
            backoffMs = 500;
            // Ask for everything the launcher offers. Answers arrive as normal messages.
            if (has("theme")) send(msg("theme.get"));
            if (has("profile")) send(msg("profile.get"));
            if (has("coins")) send(msg("coins.get"));
            if (has("party")) send(msg("party.get"));
            // protocol 2: PK identity and the shared settings object
            if (has("pk.profile")) send(msg("pk.profile.get"));
            if (has("client.settings")) send(msg("client.settings.get"));
        }
        gameThread.execute(() -> onMessage.accept(o));   // unknown types: the consumer ignores them
    }

    private final class Listener implements WebSocket.Listener {
        private final StringBuilder buf = new StringBuilder();

        @Override public void onOpen(WebSocket s) {
            ws = s;
            JsonObject hello = msg("hello");               // MUST be the first message, within 5 s
            hello.addProperty("token", token);
            hello.addProperty("client", "pk-client");      // exact string, checked by the launcher
            hello.addProperty("version", clientVersion);
            hello.addProperty("minecraft", mcVersion);
            hello.addProperty("protocol", PROTOCOL);
            s.sendText(hello.toString(), true);
            s.request(1);
        }

        @Override public CompletionStage<?> onText(WebSocket s, CharSequence data, boolean last) {
            buf.append(data);
            if (buf.length() > 1_048_576) buf.setLength(0);  // launcher never sends > 1 MiB
            if (last) { String m = buf.toString(); buf.setLength(0); handle(m); }
            s.request(1);
            return null;
        }

        @Override public CompletionStage<?> onClose(WebSocket s, int code, String reason) { reconnect(); return null; }

        @Override public void onError(WebSocket s, Throwable error) { reconnect(); }
    }

    private static String first(String a, String b) {
        if (a != null && !a.isBlank()) return a.trim();
        return b != null && !b.isBlank() ? b.trim() : null;
    }

    /** Smoke test against the real launcher or tools/pk_bridge_mock.py:
     *  java -cp gson.jar:. -Dpk.bridge.port=P -Dpk.bridge.token=T gg.pk.client.bridge.MiniBridge */
    public static void main(String[] args) throws Exception {
        MiniBridge b = new MiniBridge(Runnable::run, m -> System.out.println("<- " + m), "dev", "1.21.4");
        if (!b.start()) { System.out.println("not launched by PK (no pk.bridge.port/token)"); return; }
        Thread.sleep(1500);
        JsonObject st = msg("game.status");
        st.addProperty("server", "mc.hypixel.net"); st.addProperty("fps", 144);
        st.addProperty("screen", "world"); st.addProperty("ping", 42);
        if (b.has("game.status")) b.send(st);
        JsonObject vc = msg("voice.control"); vc.addProperty("action", "toggle_mute");
        if (b.has("voice.control")) b.send(vc);
        JsonObject pc = msg("party.chat"); pc.addProperty("body", "gg from MiniBridge");
        if (b.has("party.chat")) b.send(pc);
        if (b.has("pk.players")) {
            JsonObject lk = msg("pk.players.lookup"); lk.addProperty("id", "l1");
            JsonArray u = new JsonArray(); u.add("853c80ef3c3749fdaa49938b674adae6"); u.add("00000000000000000000000000000001");
            lk.add("uuids", u);
            b.send(lk);
        }
        JsonObject ping = msg("ping"); ping.addProperty("id", "p1");
        b.send(ping);
        Thread.sleep(1500);
        b.close();
    }
}
