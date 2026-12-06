package gg.pk.legacy.bridge;

import com.google.gson.JsonObject;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * PK Launcher bridge for 1.8.9: loopback WebSocket to 127.0.0.1 on the port and per-launch token the launcher passes
 * (-Dpk.bridge.port / -Dpk.bridge.token, or PK_BRIDGE_PORT / PK_BRIDGE_TOKEN). Same protocol as the 1.21 client
 * (docs/BRIDGE.md, protocol 2): hello within 5 s, CONNECTED only after hello.ok, reconnect backoff 0.5 s doubling to
 * 10 s. Network work runs on one daemon thread plus a reader thread; every message is handed to the game thread
 * through {@code gameThread}. No Microsoft/Minecraft tokens ever cross the bridge.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class PkBridge {
    public enum State { NOT_LAUNCHED_BY_PK, CONNECTING, CONNECTED, DISCONNECTED }

    public static final long MIN_BACKOFF_MS = 500;
    public static final long MAX_BACKOFF_MS = 10000;
    public static final long HELLO_TIMEOUT_MS = 5000;

    /** Gets every launcher message (type + object) on the game thread, and state changes. */
    public interface Listener {
        void onMessage(String type, JsonObject msg);
        void onState(State state);
    }

    private final Executor gameThread;
    private final Listener listener;
    private final String clientVersion;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
        @Override public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "PK Bridge");
            t.setDaemon(true);
            return t;
        }
    });

    private volatile State state = State.NOT_LAUNCHED_BY_PK;
    private volatile Set<String> features = Collections.emptySet();
    private volatile WsClient socket;
    private volatile boolean closed, refused;
    private volatile long backoffMs = MIN_BACKOFF_MS;
    private volatile String lastError;
    private final AtomicBoolean reconnectPending = new AtomicBoolean();
    private ScheduledFuture<?> helloTimeout;
    private int port;
    private String token;

    public PkBridge(Executor gameThread, Listener listener, String clientVersion) {
        this.gameThread = gameThread;
        this.listener = listener;
        this.clientVersion = clientVersion;
    }

    public State state() { return state; }
    public boolean isConnected() { return state == State.CONNECTED; }
    public boolean launchedByPk() { return state != State.NOT_LAUNCHED_BY_PK; }
    public String lastError() { return lastError; }

    public boolean hasFeature(String f) { return isConnected() && features.contains(f); }

    static long nextBackoff(long current) { return Math.min(MAX_BACKOFF_MS, Math.max(MIN_BACKOFF_MS, current * 2)); }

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
        if (!Protocol.isBlank(a)) return a.trim();
        if (!Protocol.isBlank(b)) return b.trim();
        return null;
    }

    public void start() { start(System.getProperties(), System.getenv()); }

    /** Reads the launch settings; does nothing (NOT_LAUNCHED_BY_PK) without a port and token. */
    public void start(Properties props, Map<String, String> env) {
        Integer p = parsePort(firstNonBlank(props.getProperty("pk.bridge.port"), env.get("PK_BRIDGE_PORT")));
        String t = firstNonBlank(props.getProperty("pk.bridge.token"), env.get("PK_BRIDGE_TOKEN"));
        if (p == null || t == null) {
            state = State.NOT_LAUNCHED_BY_PK;
            return;
        }
        port = p;
        token = t;
        scheduler.execute(new Runnable() { @Override public void run() { connect(); } });
    }

    private void connect() {
        if (closed || refused) return;
        reconnectPending.set(false);
        setState(State.CONNECTING);
        final WsClient ws;
        try {
            ws = WsClient.connect("127.0.0.1", port, "/pk-client?token=" + enc(token), token, 3000);
        } catch (Exception e) {
            scheduleReconnect();
            return;
        }
        socket = ws;
        ws.sendText(Protocol.hello(token, clientVersion).toString());
        helloTimeout = scheduler.schedule(new Runnable() {
            @Override public void run() {
                if (state != State.CONNECTED && socket == ws) ws.close();
            }
        }, HELLO_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        Thread reader = new Thread(new Runnable() {
            @Override public void run() {
                ws.readLoop(new WsClient.Handler() {
                    @Override public void onText(String text) { handle(text); }
                    @Override public void onClose(String reason) {
                        if (socket == ws) scheduleReconnect();
                    }
                });
            }
        }, "PK Bridge reader");
        reader.setDaemon(true);
        reader.start();
    }

    private static String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return s;
        }
    }

    private void scheduleReconnect() {
        if (!reconnectPending.compareAndSet(false, true)) return;
        socket = null;
        if (closed) return;
        setState(State.DISCONNECTED);
        if (refused) return;
        long wait = backoffMs;
        backoffMs = nextBackoff(backoffMs);
        try {
            scheduler.schedule(new Runnable() { @Override public void run() { connect(); } }, wait, TimeUnit.MILLISECONDS);
        } catch (RuntimeException ignored) {
            // scheduler shut down: the game is closing
        }
    }

    private void handle(String raw) {
        final JsonObject o = Protocol.parse(raw);
        if (o == null) return;
        final String type = Protocol.type(o);
        if ("hello.ok".equals(type)) {
            features = Protocol.features(o);
            backoffMs = MIN_BACKOFF_MS;
            if (helloTimeout != null) helloTimeout.cancel(false);
            setState(State.CONNECTED);
            for (String r : Protocol.INITIAL_REQUESTS) send(Protocol.simple(r));
            if (features.contains("account.list")) send(Protocol.simple("account.list"));
        } else if ("error".equals(type)) {
            lastError = Protocol.limit(Protocol.str(o, "message"), 160);
            String code = Protocol.str(o, "code");
            if ("old_client".equals(code)) refused = true;
        }
        gameThread.execute(new Runnable() { @Override public void run() { listener.onMessage(type, o); } });
    }

    private void setState(final State s) {
        state = s;
        if (s != State.CONNECTED) features = Collections.emptySet();
        gameThread.execute(new Runnable() { @Override public void run() { listener.onState(s); } });
    }

    /** Sends when connected (hello is sent directly). Never throws, never blocks the game thread. */
    public void send(JsonObject msg) {
        final WsClient ws = socket;
        if (ws == null || state != State.CONNECTED) return;
        final String text = msg.toString();
        try {
            scheduler.execute(new Runnable() { @Override public void run() { ws.sendText(text); } });
        } catch (RuntimeException ignored) {
        }
    }

    public String applySkin(byte[] png, boolean slim) {
        if (!hasFeature("skin.apply") || Protocol.checkSkinPng(png) != null) return null;
        String id = Protocol.nextId();
        send(Protocol.skinApply(id, png, slim));
        return id;
    }

    public String switchAccount(String uuid) {
        if (!hasFeature("account.switch") || !Protocol.isUuid(uuid)) return null;
        String id = Protocol.nextId();
        send(Protocol.accountSwitch(id, uuid));
        return id;
    }

    public String lookupPlayers(Collection<String> uuids) {
        if (!hasFeature("pk.players")) return null;
        String id = Protocol.nextId();
        JsonObject m = Protocol.playersLookup(id, uuids);
        if (m == null) return null;
        send(m);
        return id;
    }

    public boolean sendClientSettings(JsonObject settings) {
        if (!hasFeature("client.settings")) return false;
        JsonObject m = Protocol.clientSettingsSet(settings);
        if (m == null) return false;
        send(m);
        return true;
    }

    public void sendGameStatus(String server, int fps, String screen, int ping) {
        if (hasFeature("game.status")) send(Protocol.gameStatus(server, fps, screen, ping));
    }

    public void request(String type) { send(Protocol.simple(type)); }

    public void close() {
        closed = true;
        WsClient ws = socket;
        if (ws != null) ws.close();
        scheduler.shutdownNow();
    }
}
