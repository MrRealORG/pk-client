package gg.pk.client.bridge;

import com.google.gson.JsonObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Client side of the PK Launcher bridge: a WebSocket to 127.0.0.1 on the port and one-time token the launcher
 * passes at launch (-Dpk.bridge.port / -Dpk.bridge.token, or PK_BRIDGE_PORT / PK_BRIDGE_TOKEN).
 * Protocol 2: hello within 5 s of the socket opening, CONNECTED only after hello.ok, reconnect backoff 0.5 s doubling
 * to 10 s. All network work is on a daemon thread; every callback is posted to the game thread through {@code gameThread}.
 * When the launcher isn't there, PK Client keeps working and features that need it say so.
 * Protocol: docs/BRIDGE.md. No Microsoft/Minecraft access tokens ever come over this connection.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class PkBridge {
    private static final Logger LOG = LoggerFactory.getLogger("PK Client");

    public enum State { NOT_LAUNCHED_BY_PK, CONNECTING, CONNECTED, DISCONNECTED }

    /** What the PK Menu chip shows: CONNECTED once the launcher answered hello, else OFFLINE. */
    public enum Status { CONNECTED, OFFLINE }

    /** First reconnect wait; doubles up to {@link #MAX_BACKOFF_MS}. */
    public static final long MIN_BACKOFF_MS = 500;
    public static final long MAX_BACKOFF_MS = 10_000;
    /** The launcher must answer hello within this, else the socket is dropped and retried. */
    public static final long HELLO_TIMEOUT_MS = 5_000;

    public interface Listener {
        void onTheme(BridgeMessages.Theme theme);
        void onNews(List<BridgeMessages.NewsItem> items);
        void onQuickJoin(List<BridgeMessages.QuickJoin> servers);
        void onState(State state);
        void onSkin(BridgeMessages.Skin skin);
        void onCoins(long balance);
        /** Launcher answered hello (protocol 1+). Older launchers never send it. */
        default void onHello(BridgeMessages.HelloOk hello) {}
        default void onProfile(BridgeMessages.Profile profile) {}
        default void onAccounts(List<BridgeMessages.Account> accounts) {}
        /** Result of {@link #applySkin}; a successful change also arrives as onSkin (skin.changed). */
        default void onSkinApplied(BridgeMessages.Result result) {}
        /** Result of {@link #switchAccount}. The game keeps its session; the launcher asks to relaunch. */
        default void onAccountSwitched(BridgeMessages.Result result) {}
        default void onError(BridgeMessages.ErrorMsg error) {}
        /** PK Party state from the launcher (voice runs in the launcher; this feeds the in-game overlay). */
        default void onParty(BridgeMessages.PartyState party) {}
        /** skin.changed only (the player changed their Minecraft skin through the launcher); also sent to onSkin. */
        default void onSkinChanged(BridgeMessages.Skin skin) {}
        /** pk.profile / pk.profile.changed (protocol 2). Signed out = {@link BridgeMessages.PkProfile#SIGNED_OUT}. */
        default void onPkProfile(BridgeMessages.PkProfile profile) {}
        /** pk.players answer to {@link #lookupPlayers} (protocol 2). */
        default void onPkPlayers(BridgeMessages.PkPlayers players) {}
        /** client.settings from the launcher (protocol 2). Apply it; never echo it back. */
        default void onClientSettings(JsonObject settings) {}
    }

    private final Executor gameThread;
    private final Listener listener;
    private final String clientVersion;
    private final String mcVersion;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "PK Bridge");
        t.setDaemon(true);
        return t;
    });
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    private volatile State state = State.NOT_LAUNCHED_BY_PK;
    private volatile BridgeMessages.HelloOk hello;
    private volatile WebSocket socket;
    private volatile boolean closed;
    private int port;
    private String token;
    private volatile long backoffMs = MIN_BACKOFF_MS;
    private volatile boolean refused;   // launcher said old_client: retrying can't help
    private volatile BridgeMessages.ErrorMsg lastError;
    private final java.util.concurrent.atomic.AtomicBoolean reconnectPending = new java.util.concurrent.atomic.AtomicBoolean(false);

    public PkBridge(Executor gameThread, Listener listener, String clientVersion, String mcVersion) {
        this.gameThread = gameThread;
        this.listener = listener;
        this.clientVersion = clientVersion;
        this.mcVersion = mcVersion;
    }

    public State state() { return state; }

    public boolean isConnected() { return state == State.CONNECTED; }

    /** CONNECTED / OFFLINE for the PK Menu chip. Safe from any thread. */
    public Status status() { return state == State.CONNECTED ? Status.CONNECTED : Status.OFFLINE; }

    /** Last error the launcher sent (plain words in {@code message()}), or null. */
    public BridgeMessages.ErrorMsg lastError() { return lastError; }

    /** Next reconnect wait in ms (for tests and the status page). */
    long backoffMs() { return backoffMs; }

    /** Backoff after {@code current}: doubles, capped at 10 s. */
    static long nextBackoff(long current) { return Math.min(MAX_BACKOFF_MS, Math.max(MIN_BACKOFF_MS, current * 2)); }

    /** The launcher's hello.ok, or null before it arrives / with an older launcher. */
    public BridgeMessages.HelloOk hello() { return hello; }

    /** True when the connected launcher offers a feature (see docs/BRIDGE.md §5). */
    public boolean hasFeature(String feature) {
        BridgeMessages.HelloOk h = hello;
        return isConnected() && h != null && h.has(feature);
    }

    /** Reads launch settings and starts connecting. Safe to call once. */
    public void start() { start(System.getProperties(), System.getenv()); }

    void start(java.util.Properties props, Map<String, String> env) {
        String p = firstNonBlank(props.getProperty("pk.bridge.port"), env.get("PK_BRIDGE_PORT"));
        String t = firstNonBlank(props.getProperty("pk.bridge.token"), env.get("PK_BRIDGE_TOKEN"));
        Integer parsedPort = parsePort(p);
        if (parsedPort == null || t == null) {
            setState(State.NOT_LAUNCHED_BY_PK);
            return;
        }
        this.port = parsedPort;
        this.token = t;
        scheduler.execute(this::connect);
    }

    static Integer parsePort(String p) {
        if (p == null) return null;
        try {
            int v = Integer.parseInt(p.trim());
            return v > 0 && v < 65536 ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) return a.trim();
        if (b != null && !b.isBlank()) return b.trim();
        return null;
    }

    private void connect() {
        if (closed || refused) return;
        reconnectPending.set(false);
        setState(State.CONNECTING);
        URI uri = URI.create("ws://127.0.0.1:" + port + "/pk-client?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8));
        http.newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .header("X-PK-Token", token)
                .buildAsync(uri, new Handler())
                .whenComplete((ws, err) -> {
                    if (err != null) {
                        LOG.debug("PK Launcher bridge not reachable: {}", err.toString());
                        scheduleReconnect();
                    }
                });
    }

    private void scheduleReconnect() {
        if (!reconnectPending.compareAndSet(false, true)) return;
        socket = null;
        if (closed) return;
        setState(State.DISCONNECTED);
        if (refused) return;
        long wait = backoffMs;
        backoffMs = nextBackoff(backoffMs);
        scheduler.schedule(this::connect, wait, TimeUnit.MILLISECONDS);
    }

    private static final java.util.Map<String, java.util.function.Consumer<JsonObject>> EXTRA = new java.util.concurrent.ConcurrentHashMap<>();

    /** Registers a handler (game thread) for a message type the core switch does not know. Used by v4 features. */
    public static void on(String type, java.util.function.Consumer<JsonObject> handler) { EXTRA.put(type, handler); }

    /** Sends a message if connected. Never throws. */
    public void send(JsonObject msg) {
        WebSocket ws = socket;
        if (ws == null || state != State.CONNECTED) return;
        String text = msg.toString();
        scheduler.execute(() -> {
            try {
                ws.sendText(text, true).exceptionally(e -> null).toCompletableFuture().join();
            } catch (RuntimeException e) {
                LOG.debug("PK bridge send failed", e);
            }
        });
    }

    public void requestTheme() { send(simple("theme.get")); }

    public void requestProfile() { send(simple("profile.get")); }

    public void requestAccounts() { send(simple("account.list")); }

    /**
     * Asks the launcher to put this skin on the player's Minecraft profile (official Minecraft Services API,
     * done by the launcher). Returns the request id, or null when the PNG is invalid or the launcher can't do it.
     */
    public String applySkin(byte[] png, boolean slim) {
        if (!hasFeature("skin.apply") || BridgeMessages.checkSkinPng(png) != null) return null;
        String id = BridgeMessages.nextId();
        send(BridgeMessages.skinApply(id, png, slim));
        return id;
    }

    /** Asks the launcher to make a saved account active. Returns the request id, or null when unavailable. */
    public String switchAccount(String uuid) {
        if (!hasFeature("account.switch") || !BridgeMessages.isUuid(uuid)) return null;
        String id = BridgeMessages.nextId();
        send(BridgeMessages.accountSwitch(id, uuid));
        return id;
    }

    /**
     * Asks the launcher which of these Minecraft UUIDs are PK players (1–100). Returns the request id, or null when
     * the launcher can't (offline / older launcher) or the list is empty or too long. Answer: {@link Listener#onPkPlayers}.
     */
    public String lookupPlayers(java.util.Collection<String> uuids) {
        if (!hasFeature("pk.players")) return null;
        String id = BridgeMessages.nextId();
        JsonObject m = BridgeMessages.playersLookup(id, uuids);
        if (m == null) return null;
        send(m);
        return id;
    }

    /** Sends the shared PK Client settings object (client.settings.set). False when the launcher can't take it. */
    public boolean sendClientSettings(JsonObject settings) {
        if (!hasFeature("client.settings")) return false;
        JsonObject m = BridgeMessages.clientSettingsSet(settings);
        if (m == null) return false;
        send(m);
        return true;
    }

    public void requestPkProfile() { send(simple("pk.profile.get")); }

    public void requestClientSettings() { send(simple("client.settings.get")); }

    public void sendGameStatus(String server, int fps, String screen) {
        sendGameStatus(server, fps, screen, -1);
    }

    public void sendGameStatus(String server, int fps, String screen, int ping) {
        if (hasFeature("game.status")) send(BridgeMessages.gameStatus(server, fps, screen, ping));
    }

    /** Mute / deafen / push-to-talk for the launcher's party voice. False when the launcher can't take it. */
    public boolean voiceControl(String action) {
        JsonObject m = BridgeMessages.voiceControl(action);
        if (m == null || !hasFeature("voice.control")) return false;
        send(m);
        return true;
    }

    /** Sends a party chat line through the launcher. False when it can't. */
    public boolean partyChat(String body) {
        JsonObject m = BridgeMessages.partyChat(body);
        if (m == null || !hasFeature("party.chat")) return false;
        send(m);
        return true;
    }

    public void close() {
        closed = true;
        WebSocket ws = socket;
        if (ws != null) ws.sendClose(WebSocket.NORMAL_CLOSURE, "game closing");
        scheduler.shutdownNow();
    }

    /** Asked right after hello.ok (docs/BRIDGE.md §4), in this order. */
    static final List<String> INITIAL_REQUESTS = List.of("profile.get", "pk.profile.get", "theme.get", "coins.get",
            "news.list", "quickjoin.list", "client.settings.get", "skin.get");

    private static JsonObject simple(String type) {
        JsonObject o = new JsonObject();
        o.addProperty("type", type);
        return o;
    }

    private void setState(State s) {
        state = s;
        if (s != State.CONNECTED) hello = null;
        gameThread.execute(() -> listener.onState(s));
    }

    private void handle(String raw) {
        JsonObject o = BridgeMessages.parse(raw);
        if (o == null) return;
        switch (BridgeMessages.type(o)) {
            case "theme", "theme.changed" -> {
                BridgeMessages.Theme th = BridgeMessages.theme(o);
                gameThread.execute(() -> listener.onTheme(th));
            }
            case "news.list" -> {
                var items = BridgeMessages.news(o);
                gameThread.execute(() -> listener.onNews(items));
            }
            case "quickjoin.list" -> {
                var servers = BridgeMessages.quickJoin(o);
                gameThread.execute(() -> listener.onQuickJoin(servers));
            }
            case "coins", "coins.changed" -> {
                Long c = BridgeMessages.coins(o);
                if (c != null) gameThread.execute(() -> listener.onCoins(c));
            }
            case "skin", "skin.changed" -> {
                BridgeMessages.Skin sk = BridgeMessages.skin(o);
                boolean changed = "skin.changed".equals(BridgeMessages.type(o));
                if (sk != null) gameThread.execute(() -> {
                    listener.onSkin(sk);
                    if (changed) listener.onSkinChanged(sk);
                });
            }
            case "hello.ok" -> {
                BridgeMessages.HelloOk h = BridgeMessages.helloOk(o);
                backoffMs = MIN_BACKOFF_MS;
                lastError = null;
                setState(State.CONNECTED);
                hello = h;
                gameThread.execute(() -> listener.onHello(h));
                // Everything the game shows, asked once per connection. Pushes keep it live afterwards.
                for (String t : INITIAL_REQUESTS) send(simple(t));
                if (h.has("account.list")) send(simple("account.list"));
                if (h.has("party")) send(simple("party.get"));
            }
            case "pk.profile", "pk.profile.changed" -> {
                BridgeMessages.PkProfile p = BridgeMessages.pkProfile(o);
                gameThread.execute(() -> listener.onPkProfile(p));
            }
            case "pk.players" -> {
                BridgeMessages.PkPlayers p = BridgeMessages.pkPlayers(o);
                gameThread.execute(() -> listener.onPkPlayers(p));
            }
            case "client.settings" -> {
                JsonObject cs = BridgeMessages.clientSettings(o);
                if (cs != null) gameThread.execute(() -> listener.onClientSettings(cs));
            }
            case "profile" -> {
                BridgeMessages.Profile p = BridgeMessages.profile(o);
                if (p != null) gameThread.execute(() -> listener.onProfile(p));
            }
            case "account.list" -> {
                var list = BridgeMessages.accounts(o);
                gameThread.execute(() -> listener.onAccounts(list));
            }
            case "skin.apply.result" -> {
                BridgeMessages.Result r = BridgeMessages.result(o);
                gameThread.execute(() -> listener.onSkinApplied(r));
            }
            case "account.switch.result" -> {
                BridgeMessages.Result r = BridgeMessages.result(o);
                if (r.ok()) send(simple("account.list"));
                gameThread.execute(() -> listener.onAccountSwitched(r));
            }
            case "party.state" -> {
                BridgeMessages.PartyState p = BridgeMessages.party(o);
                gameThread.execute(() -> listener.onParty(p));
            }
            case "error" -> {
                BridgeMessages.ErrorMsg e = BridgeMessages.error(o);
                lastError = e;
                if ("old_client".equals(e.code())) refused = true;
                gameThread.execute(() -> listener.onError(e));
            }
            default -> {
                // v4 features register their own message types (emotes, content store, Studio clips)
                java.util.function.Consumer<JsonObject> h = EXTRA.get(BridgeMessages.type(o));
                if (h != null) gameThread.execute(() -> h.accept(o));
                /* other unknown messages are ignored on purpose (newer launcher) */
            }
        }
    }

    private final class Handler implements WebSocket.Listener {
        private final StringBuilder buffer = new StringBuilder();

        @Override
        public void onOpen(WebSocket ws) {
            socket = ws;
            // Stay CONNECTING until hello.ok: only then does the launcher accept requests.
            ws.sendText(BridgeMessages.hello(token, clientVersion, mcVersion).toString(), true);
            scheduler.schedule(() -> {
                if (socket == ws && state != State.CONNECTED && !closed) {
                    LOG.debug("PK Launcher did not answer hello in time; retrying");
                    ws.abort();
                    scheduleReconnect();
                }
            }, HELLO_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            ws.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            buffer.append(data);
            if (buffer.length() > 1_000_000) buffer.setLength(0); // refuse oversized messages
            if (last) {
                String msg = buffer.toString();
                buffer.setLength(0);
                try {
                    handle(msg);
                } catch (RuntimeException e) {
                    LOG.debug("PK bridge message ignored", e);
                }
            }
            ws.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket ws, int statusCode, String reason) {
            if (socket == ws) scheduleReconnect();
            return null;
        }

        @Override
        public void onError(WebSocket ws, Throwable error) {
            LOG.debug("PK bridge error: {}", error.toString());
            if (socket == ws) scheduleReconnect();
        }
    }
}
