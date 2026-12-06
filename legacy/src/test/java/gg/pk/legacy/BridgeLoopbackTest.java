package gg.pk.legacy;

import com.google.gson.JsonObject;
import gg.pk.legacy.bridge.PkBridge;
import gg.pk.legacy.bridge.Protocol;
import gg.pk.legacy.bridge.WsClient;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end bridge test against a tiny in-test launcher on 127.0.0.1: checks the upgrade request (path, token,
 * no Origin), that hello is the first message with the token, that hello.ok makes us CONNECTED, and that the
 * initial requests and pushes flow. Same protocol as docs/BRIDGE.md.
 */
class BridgeLoopbackTest {
    @Test
    void connectsHelloAndRequests() throws Exception {
        final ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
        final List<String> received = Collections.synchronizedList(new ArrayList<String>());
        final String[] requestHead = new String[1];
        final CountDownLatch gotRequests = new CountDownLatch(1);
        Thread launcher = new Thread(new Runnable() {
            public void run() {
                try {
                    Socket s = server.accept();
                    InputStream in = s.getInputStream();
                    OutputStream out = s.getOutputStream();
                    StringBuilder head = new StringBuilder();
                    while (!head.toString().endsWith("\r\n\r\n")) head.append((char) in.read());
                    requestHead[0] = head.toString();
                    String key = null;
                    for (String line : head.toString().split("\r\n"))
                        if (line.toLowerCase().startsWith("sec-websocket-key:")) key = line.substring(18).trim();
                    out.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
                            + "Sec-WebSocket-Accept: " + WsClient.acceptFor(key) + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                    DataInputStream din = new DataInputStream(in);
                    String hello = readFrame(din);
                    received.add(hello);
                    send(out, "{\"type\":\"hello.ok\",\"protocol\":2,\"minProtocol\":1,\"features\":[\"skin.apply\",\"pk.players\",\"client.settings\",\"account.list\",\"game.status\"]}");
                    for (int i = 0; i < Protocol.INITIAL_REQUESTS.length + 1; i++) received.add(readFrame(din));
                    send(out, "{\"type\":\"pk.profile\",\"signedIn\":true,\"pkUsername\":\"Tester\",\"role\":\"admin\"}");
                    gotRequests.countDown();
                    Thread.sleep(500);
                    s.close();
                } catch (Exception e) {
                    gotRequests.countDown();
                }
            }
        });
        launcher.setDaemon(true);
        launcher.start();

        final List<String> types = Collections.synchronizedList(new ArrayList<String>());
        final CountDownLatch profile = new CountDownLatch(1);
        PkBridge bridge = new PkBridge(new Executor() { public void execute(Runnable r) { r.run(); } }, new PkBridge.Listener() {
            public void onMessage(String type, JsonObject msg) {
                types.add(type);
                if ("pk.profile".equals(type)) profile.countDown();
            }
            public void onState(PkBridge.State state) { }
        }, "test");
        Properties p = new Properties();
        p.setProperty("pk.bridge.port", String.valueOf(server.getLocalPort()));
        p.setProperty("pk.bridge.token", "abc123");
        bridge.start(p, new HashMap<String, String>());
        assertTrue(gotRequests.await(10, TimeUnit.SECONDS));
        assertTrue(profile.await(5, TimeUnit.SECONDS));

        assertTrue(requestHead[0].startsWith("GET /pk-client?token=abc123 HTTP/1.1"), requestHead[0]);
        assertTrue(requestHead[0].contains("X-PK-Token: abc123"));
        assertFalse(requestHead[0].toLowerCase().contains("origin:"));
        JsonObject hello = Protocol.parse(received.get(0));
        assertEquals("hello", Protocol.type(hello));
        assertEquals("abc123", Protocol.str(hello, "token"));
        assertTrue(bridge.isConnected() || types.contains("hello.ok"));
        List<String> asked = new ArrayList<String>();
        for (int i = 1; i < received.size(); i++) asked.add(Protocol.type(Protocol.parse(received.get(i))));
        assertTrue(asked.contains("pk.profile.get"), asked.toString());
        assertTrue(asked.contains("client.settings.get"), asked.toString());
        assertTrue(asked.contains("account.list"), asked.toString());
        assertTrue(types.contains("pk.profile"));
        bridge.close();
        server.close();
    }

    @Test
    void notLaunchedByPkWithoutPortOrToken() {
        PkBridge b = new PkBridge(new Executor() { public void execute(Runnable r) { r.run(); } }, null, "t");
        b.start(new Properties(), new HashMap<String, String>());
        assertEquals(PkBridge.State.NOT_LAUNCHED_BY_PK, b.state());
        assertFalse(b.launchedByPk());
        b.close();
    }

    static String readFrame(DataInputStream in) throws Exception {
        int b0 = in.readUnsignedByte(), b1 = in.readUnsignedByte();
        long len = b1 & 0x7F;
        if (len == 126) len = in.readUnsignedShort();
        else if (len == 127) len = in.readLong();
        assertTrue((b1 & 0x80) != 0, "client frames must be masked");
        byte[] mask = new byte[4];
        in.readFully(mask);
        byte[] p = new byte[(int) len];
        in.readFully(p);
        for (int i = 0; i < p.length; i++) p[i] ^= mask[i & 3];
        assertEquals(0x81, b0);
        return new String(p, StandardCharsets.UTF_8);
    }

    static void send(OutputStream out, String text) throws Exception {
        byte[] p = text.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream f = new ByteArrayOutputStream();
        f.write(0x81);
        if (p.length < 126) f.write(p.length);
        else { f.write(126); f.write(p.length >>> 8); f.write(p.length & 0xFF); }
        f.write(p);
        out.write(f.toByteArray());
        out.flush();
    }
}
