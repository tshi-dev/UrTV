package sa.urtv.screensaver;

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
import java.util.HashMap;
import java.util.Map;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * The link: phones that are not on the TV's Wi-Fi reach a game's room through urtv.tv (UrTV/website/RELAY-PROTOCOL.txt; docs/LINK.md). The TV opens the
 * connection, nothing is opened towards the home. Every message is closed with a key that is only in the code on the screen: the relay cannot read one.
 * It answers the game's own questions (Api: QuizServer.api) and has no way to anything else of the TV. No Android here: tested on a plain JVM.
 */
final class RelayLink {
    /** the answer to one question as JSON; null: there is no such question */
    interface Api { String answer(boolean get, String path, String text); }

    /** A one-shot binary connection for two TVs. No phone routes, reconnect or replay of a round. */
    interface Peer {
        void receive(byte[] frame);
        void disconnected();
    }
    private final Peer peer;
    private final String path;

    static final int MAX = 9 * 1024 + 4, VISITS = 2000, A_SECOND = 20;
    private static final int PING_MS = 25_000, CONNECT_MS = 8_000;
    private static final String HEX = "0123456789abcdef", B64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

    private final URI relay; private final Api api; private final SecureRandom rnd = new SecureRandom();
    private final String room, secret; private final SecretKeySpec in, out;
    /** what the code on the screen carries after its # */
    final String key;
    private final Map<String, Long> visits = new HashMap<>();   // the last number each visit used: an old message played again is refused
    private final Map<Integer, long[]> pace = new HashMap<>();   // {the second, how many in it}
    private volatile boolean running = true, up; private volatile Socket socket; private Thread thread;

    /** relay: wss://host, or ws:// on this very computer (the tests) */
    RelayLink(String relay, Api api) {
        this(relay, api, null, null);
    }

    RelayLink(String relay, Api api, String path, Peer peer) {
        this.relay = URI.create(relay); this.api = api; this.peer = peer;
        boolean tls = "wss".equals(this.relay.getScheme());
        if (!tls && !"127.0.0.1".equals(this.relay.getHost())) throw new IllegalArgumentException("relay");
        byte[] k = random(16);
        key = b64(k, "-_");
        room = hex(part("urtv1 room", k)); in = new SecretKeySpec(part("urtv1 p>t", k), "AES"); out = new SecretKeySpec(part("urtv1 t>p", k), "AES");
        secret = hex(random(32));
        this.path = peer == null ? "/r/" + room + "/tv" : path;
    }

    /** Called only by the game's writer thread. */
    void send(byte[] data) throws IOException {
        Socket s = socket;
        if (peer == null || !up || s == null) throw new IOException("offline");
        frame(s, 2, data);
    }

    void start() { thread = new Thread(this::loop, "urtv-link"); thread.setDaemon(true); thread.start(); }
    /** the relay has this room now (the code on the screen works) */
    boolean up() { return up; }

    /** the room is over: said to the relay, which cuts the phones and forgets it. Not on the caller's thread (a screen's). */
    void stop() {
        final boolean up0 = up;
        running = false; up = false;
        final Socket s = socket; final Thread t = thread;
        Thread bye = new Thread(() -> {
            if (s != null && up0) {   // the last word gets half a second: a line that is stuck in a write never holds the end back
                Thread say = new Thread(() -> { try { frame(s, 8, new byte[] {0x03, (byte) 0xE8}); } catch (IOException ignored) { } }, "urtv-link-last");
                say.setDaemon(true); say.start(); try { say.join(500); } catch (InterruptedException ignored) { }
            }
            shut(s);
            if (t != null) t.interrupt();
        }, "urtv-link-bye");
        bye.setDaemon(true); bye.start();
    }

    private void loop() {
        long rest = 1000;
        while (running) {
            Socket s = null;
            try {
                s = connect();
                if (!running) { shut(s); return; }
                up = true; rest = 1000;
                listen(s);
            } catch (IOException | RuntimeException e) { /* no network, the relay is away or full: again after a rest */ }
            up = false; shut(s);
            if (peer != null) { if (running) peer.disconnected(); return; }
            if (!running) return;
            try { Thread.sleep(rest); } catch (InterruptedException e) { return; }
            rest = Math.min(rest * 2, 30_000);
        }
    }

    private static void shut(Socket s) { if (s != null) try { s.close(); } catch (IOException ignored) { } }

    private Socket connect() throws IOException {
        boolean tls = "wss".equals(relay.getScheme()); String host = relay.getHost(); int port = relay.getPort() > 0 ? relay.getPort() : tls ? 443 : 80;
        IOException last = new IOException("address");
        for (InetAddress a : InetAddress.getAllByName(host)) {
            if (!running) break;
            Socket s = new Socket(); socket = s;   // stop() closes it while it still connects
            try {
                s.connect(new InetSocketAddress(a, port), CONNECT_MS); s.setTcpNoDelay(true);
                if (tls) s = Net.tls(s, host, port, CONNECT_MS); else s.setSoTimeout(CONNECT_MS);
                socket = s; hello(s, host);
                return s;
            } catch (IOException e) { last = e; shut(s); }
        }
        throw last;
    }

    private void hello(Socket s, String host) throws IOException {
        String k = b64(random(16), "+/") + "==";
        s.getOutputStream().write(("GET " + path + " HTTP/1.1\r\nHost: " + host + "\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Version: 13\r\nSec-WebSocket-Key: " + k
            + (peer == null ? "\r\nX-Urtv-Tv: " + secret : "") + "\r\nUser-Agent: urtv/2 (Android TV)\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
        ByteArrayOutputStream head = new ByteArrayOutputStream(); InputStream i = s.getInputStream(); long end = System.nanoTime() + CONNECT_MS * 1_000_000L;
        for (int b; !head.toString("ISO-8859-1").endsWith("\r\n\r\n"); head.write(b))   // byte by byte: what follows is already the first frame
            if ((b = i.read()) < 0 || head.size() > 4096 || System.nanoTime() > end) throw new IOException("hello");
        String want = b64(digest("SHA-1", (k + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.ISO_8859_1)), "+/") + "="; boolean ok = false;
        String[] lines = head.toString("ISO-8859-1").split("\r\n");
        for (String l : lines) if (l.regionMatches(true, 0, "Sec-WebSocket-Accept:", 0, 21)) ok = l.substring(21).trim().equals(want);
        if (!lines[0].startsWith("HTTP/1.1 101") || !ok) throw new IOException("refused");
    }

    private void listen(Socket s) throws IOException {
        DataInputStream i = new DataInputStream(new BufferedInputStream(s.getInputStream(), 8192)); boolean asked = false;
        while (running) {
            int first;
            s.setSoTimeout(PING_MS);
            try { first = i.read(); } catch (SocketTimeoutException e) {
                if (asked) throw e;   // the last ping had no answer: the line is dead
                frame(s, 1, "ping".getBytes(StandardCharsets.ISO_8859_1)); asked = true; continue;
            }
            if (first < 0) throw new IOException("end");
            asked = false; s.setSoTimeout(CONNECT_MS);
            int second = i.readUnsignedByte(), said = second & 127, n = said == 126 ? i.readUnsignedShort() : said;
            if ((second & 128) != 0 || said == 127 || n > MAX || (first & 0x80) == 0) throw new IOException("frame");   // a relay never masks, and never sends one in pieces
            byte[] d = new byte[n]; i.readFully(d);
            int op = first & 15;
            if (op == 8) throw new IOException("closed");
            if (op == 9) frame(s, 10, d);
            if (op == 2 && peer != null) peer.receive(d);
            else if (op == 2) { byte[] r = open(d); if (r != null) frame(s, 2, r); }
        }
    }

    /** one phone's envelope and the closed answer to it; null: not ours, played again or too fast, and nobody is told */
    byte[] open(byte[] d) {
        if (d.length < 4 + 12 + 16) return null;
        String m;
        try { Cipher c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, in, new GCMParameterSpec(128, d, 4, 12)); m = new String(c.doFinal(d, 16, d.length - 16), StandardCharsets.UTF_8); }
        catch (GeneralSecurityException e) { return null; }
        int nl = m.indexOf('\n'); String[] h = nl < 0 ? new String[0] : m.substring(0, nl).split(" ");
        if (h.length != 4 || !h[0].matches("[0-9a-f]{16}") || !h[1].matches("[0-9]{1,9}")) return null;
        long n = Long.parseLong(h[1]); Long last = visits.get(h[0]);
        if (last == null ? visits.size() >= VISITS : n <= last) return null;
        visits.put(h[0], n);
        int phone = (d[0] & 255) << 24 | (d[1] & 255) << 16 | (d[2] & 255) << 8 | d[3] & 255; long now = System.nanoTime() / 1_000_000_000L;
        if (pace.size() > 200) pace.clear();
        long[] p = pace.get(phone); if (p == null || p[0] != now) pace.put(phone, p = new long[] {now, 0});
        String a;
        if (++p[1] > A_SECOND) a = "{\"ok\":false,\"e\":\"rate\"}";
        else {
            boolean get = h[2].equals("GET"); int q = h[3].indexOf('?');
            a = !get && !h[2].equals("POST") ? null : api.answer(get, q < 0 ? h[3] : h[3].substring(0, q), get ? q < 0 ? "" : h[3].substring(q + 1) : m.substring(nl + 1));
            if (a == null) a = "{\"ok\":false,\"e\":\"route\"}";
        }
        byte[] iv = random(12), text = (h[0] + " " + h[1] + "\n" + a).getBytes(StandardCharsets.UTF_8);
        try {
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, out, new GCMParameterSpec(128, iv)); byte[] shut = c.doFinal(text), r = Arrays.copyOf(d, 16 + shut.length);
            System.arraycopy(iv, 0, r, 4, 12); System.arraycopy(shut, 0, r, 16, shut.length);
            return r;
        } catch (GeneralSecurityException e) { return null; }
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
    static byte[] part(String name, byte[] k) {
        byte[] n = name.getBytes(StandardCharsets.ISO_8859_1), a = Arrays.copyOf(n, n.length + k.length); System.arraycopy(k, 0, a, n.length, k.length);
        return Arrays.copyOf(digest("SHA-256", a), 16);
    }
    static String hex(byte[] b) { StringBuilder s = new StringBuilder(); for (byte x : b) s.append(HEX.charAt(x >> 4 & 15)).append(HEX.charAt(x & 15)); return s.toString(); }
    /** base64 without its = signs (java.util.Base64 is not on Android 5 to 7, android.util's is not on a JVM); `two`: the last two letters of the alphabet */
    static String b64(byte[] b, String two) {
        String all = B64 + two; StringBuilder s = new StringBuilder();
        for (int i = 0; i < b.length; i += 3) {
            int v = (b[i] & 255) << 16 | (i + 1 < b.length ? (b[i + 1] & 255) << 8 : 0) | (i + 2 < b.length ? b[i + 2] & 255 : 0), n = Math.min(3, b.length - i) + 1;
            for (int j = 0; j < n; j++) s.append(all.charAt(v >> (18 - 6 * j) & 63));
        }
        return s.toString();
    }
}
