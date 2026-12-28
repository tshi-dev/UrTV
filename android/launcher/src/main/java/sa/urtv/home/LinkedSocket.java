package sa.urtv.home;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.function.Function;

/** RelayLink's bounded WebSocket transport for the separate launcher APK. No guest API. */
final class LinkedSocket {
    private static final int MAX = 4100, PING_MS = 25000, CONNECT_MS = 8000;
    private final URI relay;
    private final String room, secret;
    private final Function<byte[], byte[]> answer;
    private final SecureRandom rnd = new SecureRandom();
    private volatile boolean running = true, up;
    private volatile Socket socket;
    private Thread thread;

    LinkedSocket(String url, String room, String secret, Function<byte[], byte[]> answer) {
        relay = URI.create(url);
        if (!"wss".equals(relay.getScheme()) && !"127.0.0.1".equals(relay.getHost())) throw new IllegalArgumentException();
        this.room = room; this.secret = secret; this.answer = answer;
    }

    void stop() {
        running = false; up = false;
        if (thread != null) thread.interrupt();
        new Thread(() -> shut(socket), "linked-close").start();
    }

    private Socket tls(Socket s, String host, int port) throws IOException {
        s.setSoTimeout(CONNECT_MS);
        javax.net.ssl.SSLSocket ssl = (javax.net.ssl.SSLSocket) ((javax.net.ssl.SSLSocketFactory)
                javax.net.ssl.SSLSocketFactory.getDefault()).createSocket(s, host, port, true);
        javax.net.ssl.SSLParameters params = ssl.getSSLParameters();
        params.setEndpointIdentificationAlgorithm("HTTPS");
        ssl.setSSLParameters(params);
        ssl.startHandshake();
        return ssl;
    }
    void start() { thread = new Thread(this::loop, "urtv-linked"); thread.setDaemon(true); thread.start(); }
    /** the relay has this room now (the code on the screen works) */
    boolean up() { return up; }
    private void loop() {
        long rest = 1000, since = 0;
        while (running) {
            Socket s = null;
            try {
                s = connect(); socket = s;
                if (!running) { shut(s); return; }
                up = true; since = System.nanoTime();
                listen(s);
            } catch (IOException | RuntimeException e) { /* no network, the relay is away or full: again after a rest */ }
            if (up && System.nanoTime() - since > 60_000_000_000L) rest = 1000;   // a line that is cut as soon as it opens is no reason to hurry
            up = false; shut(s);
            if (!running) return;
            try { Thread.sleep(rest + rnd.nextInt((int) rest)); } catch (InterruptedException e) { return; }
            rest = Math.min(rest * 2, 30_000);
        }
    }

    private static void shut(Socket s) { if (s != null) try { s.close(); } catch (IOException ignored) { } }

    private Socket connect() throws IOException {
        boolean tls = "wss".equals(relay.getScheme()); String host = relay.getHost(); int port = relay.getPort() > 0 ? relay.getPort() : tls ? 443 : 80;
        IOException last = new IOException("address");
        for (InetAddress a : InetAddress.getAllByName(host)) {
            if (!running) throw new IOException("closed"); Socket s = new Socket(); socket = s;
            try {
                s.connect(new InetSocketAddress(a, port), CONNECT_MS); s.setTcpNoDelay(true);
                if (tls) s = tls(s, host, port); else s.setSoTimeout(CONNECT_MS);
                if (!running) throw new IOException("closed"); hello(s, host);
                return s;
            } catch (IOException e) { last = e; shut(s); }
        }
        throw last;
    }

    private void hello(Socket s, String host) throws IOException {
        String k = Base64.getEncoder().encodeToString(random(16));
        s.getOutputStream().write(("GET /l/" + room + "/tv HTTP/1.1\r\nHost: " + host + "\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Version: 13\r\nSec-WebSocket-Key: " + k
            + "\r\nX-Urtv-Tv: " + secret + "\r\nUser-Agent: urtv/2 (Android TV)\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
        ByteArrayOutputStream head = new ByteArrayOutputStream(); InputStream i = s.getInputStream(); long end = System.nanoTime() + CONNECT_MS * 1_000_000L;
        for (int b; !head.toString("ISO-8859-1").endsWith("\r\n\r\n"); head.write(b))   // byte by byte: what follows is already the first frame
            if ((b = i.read()) < 0 || head.size() > 4096 || System.nanoTime() > end) throw new IOException("hello");
        String want = Base64.getEncoder().encodeToString(digest("SHA-1", (k + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.ISO_8859_1))); boolean ok = false;
        String[] lines = head.toString("ISO-8859-1").split("\r\n");
        for (String l : lines) if (l.regionMatches(true, 0, "Sec-WebSocket-Accept:", 0, 21)) ok = l.substring(21).trim().equals(want);
        if (!lines[0].startsWith("HTTP/1.1 101") || !ok) throw new IOException("refused");
    }

    private void listen(Socket s) throws IOException {
        DataInputStream i = new DataInputStream(new BufferedInputStream(s.getInputStream(), 8192)); boolean asked = false; long pinged = System.nanoTime();
        while (running) {
            int first;
            if (System.nanoTime() - pinged > PING_MS * 1_000_000L) { frame(s, 1, "ping".getBytes(StandardCharsets.ISO_8859_1)); pinged = System.nanoTime(); }   // also while a phone is busy: the relay knows by it that the TV is awake
            s.setSoTimeout(PING_MS);
            try { first = i.read(); } catch (SocketTimeoutException e) {
                if (asked) throw e;   // the last ping had no answer: the line is dead
                frame(s, 1, "ping".getBytes(StandardCharsets.ISO_8859_1)); asked = true; pinged = System.nanoTime(); continue;
            }
            if (first < 0) throw new IOException("end");
            asked = false; s.setSoTimeout(CONNECT_MS);
            int second = i.readUnsignedByte(), n = second & 127;
            if (n == 126) n = i.readUnsignedShort();
            if ((second & 128) != 0 || n == 127 || n > MAX || (first & 0x80) == 0) throw new IOException("frame");   // a relay never masks, and never sends one in pieces
            byte[] d = new byte[n]; i.readFully(d);
            int op = first & 15;
            if (op == 8) throw new IOException("closed");
            if (op == 9) frame(s, 10, d);
            if (op == 2 && n > 4 && running) {
                byte[] r = answer.apply(Arrays.copyOfRange(d, 4, n));
                if (r == null) continue;
                byte[] response = Arrays.copyOf(d, r.length + 4);
                System.arraycopy(r, 0, response, 4, r.length);
                frame(s, 2, response);
            }
        }
    }

    private void frame(Socket s, int op, byte[] d) throws IOException {
        if (d.length > 65535) throw new IOException("size");
        ByteArrayOutputStream b = new ByteArrayOutputStream(d.length + 8); byte[] mask = random(4);
        b.write(0x80 | op);
        if (d.length < 126) b.write(0x80 | d.length); else { b.write(0x80 | 126); b.write(d.length >> 8); b.write(d.length); }
        b.write(mask, 0, 4);
        for (int i = 0; i < d.length; i++) b.write(d[i] ^ mask[i & 3]);
        OutputStream o = s.getOutputStream();
        synchronized (this) { o.write(b.toByteArray()); o.flush(); }
    }

    private byte[] random(int n) { byte[] b = new byte[n]; rnd.nextBytes(b); return b; }
    private static byte[] digest(String how, byte[] b) { try { return MessageDigest.getInstance(how).digest(b); } catch (GeneralSecurityException e) { throw new IllegalStateException(e); } }
}
