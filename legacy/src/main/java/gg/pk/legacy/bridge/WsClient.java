package gg.pk.legacy.bridge;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;

/**
 * Tiny WebSocket client (RFC 6455) for Java 8, which has no java.net.http. Only what the PK bridge needs:
 * plain ws:// to 127.0.0.1, text frames, ping/pong, close. Client frames are masked as the RFC requires.
 * One reader thread per connection (owned by the caller); {@link #sendText} is thread-safe.
 *
 * <p>OWNER RULE: DO NOT REMOVE the PK Client repo, its code, or its launcher integration.
 */
public final class WsClient {
    /** Largest message we accept (the launcher refuses anything over 1 MiB too). */
    public static final int MAX_MESSAGE = 1024 * 1024;

    public interface Handler {
        void onText(String text);
        void onClose(String reason);
    }

    private static final SecureRandom RANDOM = new SecureRandom();
    private final Socket socket;
    private final OutputStream out;
    private final DataInputStream in;
    private volatile boolean closed;

    private WsClient(Socket socket) throws IOException {
        this.socket = socket;
        this.out = socket.getOutputStream();
        this.in = new DataInputStream(socket.getInputStream());
    }

    /** Opens the socket and does the HTTP upgrade. {@code pathAndQuery} starts with '/'. Throws on any failure. */
    public static WsClient connect(String host, int port, String pathAndQuery, String token, int timeoutMs) throws IOException {
        Socket s = new Socket();
        s.setTcpNoDelay(true);
        s.connect(new InetSocketAddress(host, port), timeoutMs);
        s.setSoTimeout(timeoutMs);
        WsClient c = new WsClient(s);
        try {
            c.handshake(host, port, pathAndQuery, token);
        } catch (IOException e) {
            try { s.close(); } catch (IOException ignored) { }
            throw e;
        }
        s.setSoTimeout(0);
        return c;
    }

    private void handshake(String host, int port, String path, String token) throws IOException {
        byte[] nonce = new byte[16];
        RANDOM.nextBytes(nonce);
        String key = Base64.getEncoder().encodeToString(nonce);
        StringBuilder req = new StringBuilder();
        req.append("GET ").append(path).append(" HTTP/1.1\r\n")
                .append("Host: ").append(host).append(':').append(port).append("\r\n")
                .append("Upgrade: websocket\r\n")
                .append("Connection: Upgrade\r\n")
                .append("Sec-WebSocket-Key: ").append(key).append("\r\n")
                .append("Sec-WebSocket-Version: 13\r\n");
        if (token != null) req.append("X-PK-Token: ").append(token).append("\r\n");
        // No Origin header on purpose: the launcher refuses any request that has one (browsers always send it).
        req.append("\r\n");
        out.write(req.toString().getBytes(StandardCharsets.US_ASCII));
        out.flush();

        String status = readLine(in);
        if (status == null || !status.startsWith("HTTP/1.1 101")) throw new IOException("bridge refused upgrade: " + status);
        String accept = null;
        String line;
        while ((line = readLine(in)) != null && !line.isEmpty()) {
            int i = line.indexOf(':');
            if (i > 0 && line.substring(0, i).trim().toLowerCase(Locale.ROOT).equals("sec-websocket-accept")) {
                accept = line.substring(i + 1).trim();
            }
        }
        if (accept == null || !accept.equals(acceptFor(key))) throw new IOException("bridge sent a bad Sec-WebSocket-Accept");
    }

    /** Sec-WebSocket-Accept for a key (RFC 6455 §4.2.2). */
    public static String acceptFor(String key) {
        try {
            MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
            byte[] d = sha1.digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.US_ASCII));
            return Base64.getEncoder().encodeToString(d);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') break;
            if (c != '\r') b.write(c);
            if (b.size() > 8192) throw new IOException("header line too long");
        }
        if (c == -1 && b.size() == 0) return null;
        return new String(b.toByteArray(), StandardCharsets.ISO_8859_1);
    }

    /** Reads frames until the socket closes. Call on a background thread. */
    public void readLoop(Handler handler) {
        String reason = "closed";
        ByteArrayOutputStream message = new ByteArrayOutputStream();
        try {
            while (!closed) {
                int b0 = in.readUnsignedByte();
                int b1 = in.readUnsignedByte();
                boolean fin = (b0 & 0x80) != 0;
                int op = b0 & 0x0F;
                boolean masked = (b1 & 0x80) != 0;
                long len = b1 & 0x7F;
                if (len == 126) len = in.readUnsignedShort();
                else if (len == 127) len = in.readLong();
                if (len < 0 || len > MAX_MESSAGE) throw new IOException("frame too big");
                byte[] mask = null;
                if (masked) { mask = new byte[4]; in.readFully(mask); }
                byte[] payload = new byte[(int) len];
                in.readFully(payload);
                if (mask != null) for (int i = 0; i < payload.length; i++) payload[i] ^= mask[i & 3];
                switch (op) {
                    case 0x0: // continuation
                    case 0x1: // text
                        message.write(payload);
                        if (message.size() > MAX_MESSAGE) throw new IOException("message too big");
                        if (fin) {
                            handler.onText(new String(message.toByteArray(), StandardCharsets.UTF_8));
                            message.reset();
                        }
                        break;
                    case 0x2: // binary: not used by the bridge
                        if (fin) message.reset();
                        break;
                    case 0x8: // close
                        reason = "launcher closed the bridge";
                        sendFrame(0x8, new byte[0]);
                        closed = true;
                        break;
                    case 0x9: // ping
                        sendFrame(0xA, payload);
                        break;
                    default: // pong / reserved
                        break;
                }
            }
        } catch (EOFException e) {
            reason = "bridge closed";
        } catch (IOException e) {
            reason = closed ? "closed" : String.valueOf(e.getMessage());
        } finally {
            close();
            handler.onClose(reason);
        }
    }

    public boolean sendText(String text) {
        try {
            sendFrame(0x1, text.getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (IOException e) {
            close();
            return false;
        }
    }

    /** Builds one masked client frame (public for the unit test). */
    public static byte[] frame(int opcode, byte[] payload, byte[] mask) {
        int len = payload.length;
        int header = 2 + (len < 126 ? 0 : len <= 0xFFFF ? 2 : 8) + 4;
        byte[] f = new byte[header + len];
        f[0] = (byte) (0x80 | opcode);
        int p = 2;
        if (len < 126) {
            f[1] = (byte) (0x80 | len);
        } else if (len <= 0xFFFF) {
            f[1] = (byte) (0x80 | 126);
            f[p++] = (byte) (len >>> 8);
            f[p++] = (byte) len;
        } else {
            f[1] = (byte) (0x80 | 127);
            for (int i = 7; i >= 0; i--) f[p++] = (byte) ((long) len >>> (8 * i));
        }
        System.arraycopy(mask, 0, f, p, 4);
        p += 4;
        for (int i = 0; i < len; i++) f[p + i] = (byte) (payload[i] ^ mask[i & 3]);
        return f;
    }

    private synchronized void sendFrame(int opcode, byte[] payload) throws IOException {
        if (closed && opcode != 0x8) throw new IOException("closed");
        byte[] mask = new byte[4];
        RANDOM.nextBytes(mask);
        out.write(frame(opcode, payload, mask));
        out.flush();
    }

    public boolean isOpen() { return !closed && !socket.isClosed(); }

    public void close() {
        if (closed && socket.isClosed()) return;
        closed = true;
        try { socket.close(); } catch (IOException ignored) { }
    }
}
