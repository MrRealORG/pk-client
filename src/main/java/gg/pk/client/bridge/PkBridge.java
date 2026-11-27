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

/**
 * Client side of the PK Launcher bridge: a WebSocket to 127.0.0.1 on the port and one-time token the launcher
 * passes at launch (-Dpk.bridge.port / -Dpk.bridge.token, or PK_BRIDGE_PORT / PK_BRIDGE_TOKEN).
 * All network work is on a daemon thread; every callback is posted to the game thread through {@code gameThread}.
 * When the launcher isn't there, PK Client keeps working and features that need it say so.
 * Protocol: docs/BRIDGE.md. No Microsoft/Minecraft access tokens ever come over this connection.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class PkBridge {
    private static final Logger LOG = LoggerFactory.getLogger("PK Client");

    public enum State { NOT_LAUNCHED_BY_PK, CONNECTING, CONNECTED, DISCONNECTED }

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
        /** Latest complete party snapshot; party voice audio stays in PK Launcher. */
        default void onParty(BridgeMessages.PartyState party) {}
        /** Result of {@link #switchAccount}. The game keeps its session; the launcher asks to relaunch. */
        default void onAccountSwitched(BridgeMessages.Result result) {}
        default void onError(BridgeMessages.ErrorMsg error) {}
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
    private volatile long backoffMs = 2000;
    private final java.util.concurrent.atomic.AtomicBoolean reconnectPending = new java.util.concurrent.atomic.AtomicBoolean(false);

    public PkBridge(Executor gameThread, Listener listener, String clientVersion, String mcVersion) {
        this.gameThread = gameThread;
        this.listener = listener;
        this.clientVersion = clientVersion;
        this.mcVersion = mcVersion;
    }

    public State state() { return state; }

    public boolean isConnected() { return state == State.CONNECTED; }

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
        if (closed) return;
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
        long wait = backoffMs;
        backoffMs = Math.min(30_000, backoffMs * 2);
        scheduler.schedule(this::connect, wait, TimeUnit.MILLISECONDS);
    }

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

    public void requestParty() {
        if (hasFeature("party")) send(simple("party.get"));
    }

    /** Sends a supported voice action to PK Launcher. Voice packets never go through the game. */
    public boolean voiceControl(String action) {
        if (!hasFeature("voice.control")) return false;
        JsonObject message = BridgeMessages.voiceControl(action);
        if (message == null) return false;
        send(message);
        return true;
    }

    /** Sends one plain-text party line through PK Launcher. */
    public boolean partyChat(String body) {
        if (!hasFeature("party.chat")) return false;
        JsonObject message = BridgeMessages.partyChat(body);
        if (message == null) return false;
        send(message);
        return true;
    }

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

    public void sendGameStatus(String server, int fps, String screen) {
        sendGameStatus(server, fps, screen, -1);
    }

    public void sendGameStatus(String server, int fps, String screen, int ping) {
        if (hasFeature("game.status")) send(BridgeMessages.gameStatus(server, fps, screen, ping));
    }

    public void close() {
        closed = true;
        WebSocket ws = socket;
        if (ws != null) ws.sendClose(WebSocket.NORMAL_CLOSURE, "game closing");
        scheduler.shutdownNow();
    }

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
            case "party.state" -> {
                BridgeMessages.PartyState party = BridgeMessages.partyState(o);
                gameThread.execute(() -> listener.onParty(party));
            }
            case "skin", "skin.changed" -> {
                BridgeMessages.Skin sk = BridgeMessages.skin(o);
                if (sk != null) gameThread.execute(() -> listener.onSkin(sk));
            }
            case "hello.ok" -> {
                BridgeMessages.HelloOk h = BridgeMessages.helloOk(o);
                hello = h;
                if (h.has("profile")) send(simple("profile.get"));
                if (h.has("account.list")) send(simple("account.list"));
                requestParty();
                gameThread.execute(() -> listener.onHello(h));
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
            case "error" -> {
                BridgeMessages.ErrorMsg e = BridgeMessages.error(o);
                gameThread.execute(() -> listener.onError(e));
            }
            default -> { /* unknown messages are ignored on purpose (newer launcher) */ }
        }
    }

    private final class Handler implements WebSocket.Listener {
        private final StringBuilder buffer = new StringBuilder();

        @Override
        public void onOpen(WebSocket ws) {
            socket = ws;
            backoffMs = 2000;
            state = State.CONNECTED;
            gameThread.execute(() -> listener.onState(State.CONNECTED));
            ws.sendText(BridgeMessages.hello(token, clientVersion, mcVersion).toString(), true);
            ws.sendText(simple("theme.get").toString(), true);
            ws.sendText(simple("news.list").toString(), true);
            ws.sendText(simple("quickjoin.list").toString(), true);
            ws.sendText(simple("skin.get").toString(), true);
            ws.sendText(simple("coins.get").toString(), true);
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
            scheduleReconnect();
            return null;
        }

        @Override
        public void onError(WebSocket ws, Throwable error) {
            LOG.debug("PK bridge error: {}", error.toString());
            scheduleReconnect();
        }
    }
}
