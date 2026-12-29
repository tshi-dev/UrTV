package sa.urtv.screensaver;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * «الأسرع»: the game-only server (no Android: tested on a plain JVM). It is not the remote-control pairing and has no route that does anything outside the game:
 * GET /&lt;code&gt; the phone page, GET /howto.js, GET /f/&lt;font&gt;.woff2, GET /p/&lt;a character's picture&gt;.webp, GET /api/state, POST /api/join, /api/answer, /api/leave. It answers only addresses of the local network
 * (private, link-local or loopback), takes bodies of 1 KB at most, closes every connection after one answer and keeps nothing on disk.
 */
final class QuizServer {
    /** where the page and the fonts come from (the app's assets; a test fakes it) */
    interface Assets { byte[] page(); byte[] font(String name); /** the moving «طريقة اللعب» of the phones (PhoneHowTo), or null */ default byte[] howto() { return null; } /** a character's picture (assets/art/people), or null */ default byte[] picture(String name) { return null; } }

    private final PhoneRoom room; private final Assets assets; private final boolean lanOnly;
    private ServerSocket socket; private ThreadPoolExecutor pool; private volatile boolean running;
    static final int BODY_MAX = 1024, DRAW_MAX = 8192, HEAD_MAX = 8192, POOL = 8;
    /** a whole request must arrive within 3 s (slow-loris); one device holds at most 4 connections; 5 wrong room codes from one address lock that address for 60 s */
    static final long DEADLINE_MS = 3000, IP_LOCK_MS = 60000; static final int PER_IP = 4, IP_WRONG = 5;
    private final Map<String, Integer> open = new HashMap<>(), wrong = new HashMap<>(); private final Map<String, Long> lockedUntil = new HashMap<>();
    private static final java.util.regex.Pattern HOST = java.util.regex.Pattern.compile("(?i)((\\d{1,3}(\\.\\d{1,3}){3})|(\\[[0-9a-f:]+\\])|localhost)(:\\d{1,5})?");

    QuizServer(PhoneRoom room, Assets assets, boolean lanOnly) { this.room = room; this.assets = assets; this.lanOnly = lanOnly; }

    String code() { return room.code(); }

    /** starts on `bind` (the TV's own local address) and a free port; returns the port */
    int start(InetAddress bind) throws IOException {
        socket = new ServerSocket(0, 16, bind);
        pool = new ThreadPoolExecutor(POOL, POOL, 10, TimeUnit.SECONDS, new ArrayBlockingQueue<>(16));
        pool.allowCoreThreadTimeOut(true);   // 8 threads at most, none kept while nobody asks
        running = true;
        Thread t = new Thread(this::loop, "quiz-server");
        t.setDaemon(true); t.start();
        return socket.getLocalPort();
    }

    void stop() {
        running = false;
        try { if (socket != null) socket.close(); } catch (IOException ignored) {}
        if (pool != null) pool.shutdownNow();
    }

    /** how long the closed room still answers its phones, which ask every second or so */
    static final long BYE_MS = 2000;
    /** the room is closed: the phones are told so for BYE_MS more, then the server goes, whatever happened to the screen */
    void stopSoon() {
        Thread t = new Thread(() -> { try { Thread.sleep(BYE_MS); } catch (InterruptedException ignored) { /* now, then */ } finally { stop(); } }, "quiz-bye");
        t.setDaemon(true); t.start();
    }

    private void loop() {
        while (running) {
            try {
                Socket s = socket.accept();
                try { pool.execute(() -> serve(s)); } catch (RejectedExecutionException e) { busy(s); }
            } catch (IOException e) { if (!running) return; }
        }
    }

    /** a connection we cannot serve now (all threads busy): a short answer, never a silent close (a reset looks like a broken TV) */
    private void busy(Socket s) {
        try (Socket c = s) {
            c.setSoTimeout(300);
            reply(c, 429, "text/plain", "busy".getBytes());
            drain(c);
        } catch (IOException ignored) { }
    }

    /** what a client has already sent is read (a little, briefly) before the socket closes, so the close is not a reset that eats the answer */
    private static void drain(Socket c) {
        try {
            c.shutdownOutput();
            c.setSoTimeout(200);
            byte[] junk = new byte[2048];
            for (int i = 0; i < 4 && c.getInputStream().read(junk) > 0; i++) { }
        } catch (IOException ignored) { }
    }

    /** private, link-local, loopback: the local network and nothing else */
    static boolean local(InetAddress a) {
        return a.isSiteLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress();
    }

    private static int count(java.util.Map<String, Integer> m, String ip) { Integer n = m.get(ip); return n == null ? 0 : n; }
    private synchronized boolean enter(String ip) {
        int n = count(open, ip);
        if (n >= PER_IP) return false;
        open.put(ip, n + 1);
        return true;
    }
    private synchronized void leave(String ip) { int n = (open.containsKey(ip) ? open.get(ip) : 1) - 1; if (n <= 0) open.remove(ip); else open.put(ip, n); }
    private synchronized boolean banned(String ip) { Long t = lockedUntil.get(ip); if (t == null) return false; if (System.currentTimeMillis() >= t) { lockedUntil.remove(ip); return false; } return true; }
    /** a request carried a wrong room code: five of them lock that one address for 60 s (a stale page on a phone cannot lock the others out) */
    private synchronized void wrongCode(String ip) {
        int n = count(wrong, ip) + 1;
        if (n >= IP_WRONG) { lockedUntil.put(ip, System.currentTimeMillis() + IP_LOCK_MS); wrong.remove(ip); } else wrong.put(ip, n);
    }

    private void serve(Socket s) {
        String ip = s.getInetAddress().getHostAddress();
        boolean counted = false;
        try (Socket c = s) {
            if (lanOnly && !local(c.getInetAddress())) return;
            if (!(counted = enter(ip))) { reply(c, 429, "text/plain", "busy".getBytes()); drain(c); return; }   // too many connections from this one device: told so, not cut
            long deadline = System.nanoTime() + DEADLINE_MS * 1_000_000L;
            c.setSoTimeout((int) DEADLINE_MS);
            InputStream in = c.getInputStream();
            ByteArrayOutputStream head = new ByteArrayOutputStream();
            int state = 0, b;
            while (state < 4 && (b = in.read()) >= 0) {   // up to the blank line
                head.write(b);
                if (head.size() > HEAD_MAX) { reply(c, 431, "text/plain", "x".getBytes()); return; }
                if (System.nanoTime() > deadline) return;
                state = (b == '\r' && (state == 0 || state == 2)) ? state + 1 : (b == '\n' && (state == 1 || state == 3)) ? state + 1 : (b == '\r' ? 1 : 0);
            }
            if (state < 4) return;
            String[] lines = head.toString("ISO-8859-1").split("\r\n");
            String[] rl = lines.length > 0 ? lines[0].split(" ") : new String[0];
            if (rl.length < 2) { reply(c, 400, "text/plain", "x".getBytes()); return; }
            int len = 0; String host = null, origin = null, site = null;
            for (int i = 1; i < lines.length; i++) {
                String l = lines[i], low = l.toLowerCase(java.util.Locale.ROOT);
                if (low.startsWith("content-length:")) { try { len = Integer.parseInt(l.substring(15).trim()); } catch (NumberFormatException e) { len = -1; } }
                else if (low.startsWith("host:")) host = l.substring(5).trim();
                else if (low.startsWith("origin:")) origin = l.substring(7).trim();
                else if (low.startsWith("sec-fetch-site:")) site = low.substring(15).trim();
            }
            // DNS rebinding: the Host must be the TV's address itself (a number), never a name; CSRF: a page from another origin can write to this address but is refused
            if (host == null || !HOST.matcher(host).matches()) { reply(c, 403, "text/plain", "x".getBytes()); return; }
            if (origin != null && !origin.equalsIgnoreCase("http://" + host)) { reply(c, 403, "text/plain", "x".getBytes()); return; }
            if (site != null && (site.equals("cross-site") || site.equals("same-site"))) { reply(c, 403, "text/plain", "x".getBytes()); return; }
            if (len < 0 || len > (rl[0].equals("POST") && rl[1].equals("/api/draw") ? DRAW_MAX : BODY_MAX)) {   // only the drawing route may carry more than a kilobyte
                 reply(c, 413, "text/plain", "x".getBytes()); return; }
            byte[] body = new byte[len];
            for (int off = 0; off < len; ) {   // the body is read first even for a locked address: answering with a body unread makes the close a connection reset
                int n = in.read(body, off, len - off);
                if (n < 0 || System.nanoTime() > deadline) { return; }
                off += n;
            }
            if (banned(ip) && !(rl[0].equals("GET") && rl[1].startsWith("/f/"))) {   // our letters still reach the page that says so: they hold nothing of the game
                boolean api = rl[1].startsWith("/api/");
                if (api) reply(c, 429, "application/json; charset=utf-8", "{\"ok\":false,\"e\":\"locked\"}".getBytes(StandardCharsets.UTF_8));
                else reply(c, 429, "text/html; charset=utf-8", LOCKED_PAGE.getBytes(StandardCharsets.UTF_8));   // a page, not the raw JSON
                drain(c);
                return;
            }
            route(c, rl[0], rl[1], new String(body, StandardCharsets.UTF_8), ip);
        } catch (IOException ignored) {
            // a phone that went away, or one too slow: nothing to do
        } finally {
            if (counted) leave(ip);
        }
    }

    private void route(Socket c, String method, String target, String body, String ip) throws IOException {
        String path = target, query = "";
        int q = target.indexOf('?');
        if (q >= 0) { path = target.substring(0, q); query = target.substring(q + 1); }
        boolean get = method.equals("GET"), post = method.equals("POST");
        if (!get && !post) { reply(c, 405, "text/plain", "x".getBytes()); return; }
        if (get && path.equals("/" + room.code())) { reply(c, 200, "text/html; charset=utf-8", assets.page()); return; }
        if (get && path.equals("/howto.js")) { byte[] h = assets.howto(); if (h == null) reply(c, 404, "text/plain", "x".getBytes()); else reply(c, 200, "text/javascript; charset=utf-8", h); return; }
        if (get && path.startsWith("/f/") && path.endsWith(".woff2")) {
            String n = path.substring(3, path.length() - 6);
            byte[] f = n.matches("[A-Za-z0-9\\-]{1,40}") ? assets.font(n) : null;
            if (f == null) reply(c, 404, "text/plain", "x".getBytes()); else reply(c, 200, "font/woff2", f);
            return;
        }
        if (get && path.startsWith("/p/")) {
            String n = path.substring(3); byte[] f = n.matches("(small/)?[a-z]{1,20}(-[a-z])?(\\.m)?\\.webp") ? assets.picture(n) : null;
            if (f == null) reply(c, 404, "text/plain", "x".getBytes()); else reply(c, 200, "image/webp", f);
            return;
        }
        String j = api(get, path, get ? query : body, () -> wrongCode(ip));
        if (j != null) { json(c, j); return; }
        if (get && path.matches("/[0-9]{4}")) { wrongCode(ip); reply(c, 404, "text/html; charset=utf-8", WRONG_CODE.getBytes(StandardCharsets.UTF_8)); return; }   // an old or wrong room code
        reply(c, 404, "text/plain", "x".getBytes());
    }

    /** the game's five questions, the same from the local network (route) and from the link (RelayLink); null: not one of them. `wrong` hears of a wrong room code. */
    String api(boolean get, String path, String text, Runnable wrong) {
        if (get && path.equals("/api/state")) {
            Map<String, String> p = form(text);
            if (!room.code().equals(p.get("c"))) { wrong.run(); return "{\"ok\":false,\"e\":\"code\"}"; }
            return room.stateFor(p.get("t"), "en".equals(p.get("l")));
        }
        if (!get && path.equals("/api/join")) {
            Map<String, String> p = form(text);
            if (!room.code().equals(p.get("c"))) wrong.run();
            QuizRoom.Result r = room.join(p.get("c"), p.get("n"), num(p.get("k"), -1), p.get("t"), p.get("p"), p.get("h")); if (r.ok && "1".equals(p.get("o"))) r.player.outside = true;   // OutsideRoom says it of each phone it brings
            return r.ok ? "{\"ok\":true,\"t\":" + QuizRoom.esc(r.player.token) + ",\"n\":" + QuizRoom.esc(r.player.name) + ",\"k\":" + r.player.color + (r.player.home.isEmpty() ? "" : ",\"h\":" + QuizRoom.esc(r.player.home)) + "}" : "{\"ok\":false,\"e\":\"" + r.error + "\"" + ("taken".equals(r.error) ? ",\"tk\":" + room.takenPeople() : "") + "}";
        }
        if (!get && path.equals("/api/answer")) {
            Map<String, String> p = form(text);
            if (!room.code().equals(p.get("c"))) { wrong.run(); return "{\"ok\":false,\"e\":\"code\"}"; }
            String e = room.answer(p.get("t"), num(p.get("q"), -1), num(p.get("a"), -1), p.get("x"), num(p.get("w"), 0));
            return e == null ? "{\"ok\":true}" : "{\"ok\":false,\"e\":\"" + e + "\"}";
        }
        if (!get && path.equals("/api/draw")) {
            Map<String, String> p = form(text);
            if (!room.code().equals(p.get("c"))) { wrong.run(); return "{\"ok\":false,\"e\":\"code\"}"; }
            String e = room.draw(p.get("t"), num(p.get("q"), -1), p.get("x"));
            return e == null ? "{\"ok\":true}" : "{\"ok\":false,\"e\":\"" + e + "\"}";
        }
        if (!get && path.equals("/api/leave")) {
            Map<String, String> p = form(text);
            if (room.code().equals(p.get("c"))) room.leave(p.get("t")); else wrong.run();
            return "{\"ok\":true}";
        }
        return null;
    }

    /** what a phone locked out after five wrong codes sees (a page, never JSON), in the games' own letters and colours (R-1369) */
    static final String LOCKED_PAGE = "<!doctype html><html lang=ar dir=rtl><meta charset=utf-8><meta name=viewport content=\"width=device-width,initial-scale=1\"><meta name=theme-color content=#101A3A><title>UrTV</title><style>@font-face{font-family:Th;font-weight:400;font-display:swap;src:url(/f/Thmanyah-Regular.woff2) format('woff2')}@font-face{font-family:Th;font-weight:700;font-display:swap;src:url(/f/ThmanyahDisplay-Bold.woff2) format('woff2')}*{box-sizing:border-box;margin:0;padding:0}html{background:#101A3A;-webkit-text-size-adjust:100%}body{min-height:100vh;display:flex;flex-direction:column;align-items:center;justify-content:center;padding:32px 24px;text-align:center;background:#101A3A;isolation:isolate;color:#fff;font:400 20px/1.5 Th,system-ui,sans-serif}body:before{content:'';position:fixed;top:0;left:0;width:100%;height:100%;z-index:-1;background:linear-gradient(#101A3A,#5A3A66,#101A3A)}h1{font-size:36px;line-height:1.35}h2{font-size:26px;line-height:1.35;margin-top:36px}p{margin-top:8px;color:#D5DAEA}a{display:block;width:100%;max-width:420px;margin-top:40px;padding:14px 14px 18px;border-radius:24px;background:#F2A93B;color:#16140F;font-size:24px;font-weight:700;line-height:1.3;text-decoration:none}</style><body><h1>محاولات كثيرة</h1><p>انتظر دقيقة وجرّب من جديد</p><h2 dir=ltr lang=en>Too many tries</h2><p dir=ltr lang=en>Wait a minute, then try again</p><a href=\"\">جرّب من جديد<br>Try again</a>";

    /** what a phone with an old or wrong code sees: the message and nothing else */
    static final String WRONG_CODE = "<!doctype html><html lang=ar dir=rtl><meta charset=utf-8><meta name=viewport content=\"width=device-width,initial-scale=1\"><meta name=theme-color content=#101A3A><title>UrTV</title><style>@font-face{font-family:Th;font-weight:400;font-display:swap;src:url(/f/Thmanyah-Regular.woff2) format('woff2')}@font-face{font-family:Th;font-weight:700;font-display:swap;src:url(/f/ThmanyahDisplay-Bold.woff2) format('woff2')}*{box-sizing:border-box;margin:0;padding:0}html{background:#101A3A;-webkit-text-size-adjust:100%}body{min-height:100vh;display:flex;flex-direction:column;align-items:center;justify-content:center;padding:32px 24px;text-align:center;background:#101A3A;isolation:isolate;color:#fff;font:400 20px/1.5 Th,system-ui,sans-serif}body:before{content:'';position:fixed;top:0;left:0;width:100%;height:100%;z-index:-1;background:linear-gradient(#101A3A,#5A3A66,#101A3A)}h1{font-size:36px;line-height:1.35}h2{font-size:26px;line-height:1.35;margin-top:36px}p{margin-top:8px;color:#D5DAEA}a{display:block;width:100%;max-width:420px;margin-top:40px;padding:14px 14px 18px;border-radius:24px;background:#F2A93B;color:#16140F;font-size:24px;font-weight:700;line-height:1.3;text-decoration:none}</style><body><h1>الرمز غلط</h1><p>صوّر الرمز اللي على التلفزيون من جديد</p><h2 dir=ltr lang=en>Wrong code</h2><p dir=ltr lang=en>Scan the code on the TV again</p>";

    private static int num(String s, int d) { try { return Integer.parseInt(s.trim()); } catch (RuntimeException e) { return d; } }

    static Map<String, String> form(String s) {
        Map<String, String> m = new HashMap<>();
        if (s == null || s.isEmpty()) return m;
        for (String kv : s.split("&")) {
            int i = kv.indexOf('=');
            try {
                if (i > 0) m.put(URLDecoder.decode(kv.substring(0, i), "UTF-8"), URLDecoder.decode(kv.substring(i + 1), "UTF-8"));
            } catch (Exception ignored) { /* a malformed pair is skipped */ }
        }
        return m;
    }

    private void json(Socket c, String j) throws IOException { reply(c, 200, "application/json; charset=utf-8", j.getBytes(StandardCharsets.UTF_8)); }

    private void reply(Socket c, int code, String type, byte[] body) throws IOException {
        String reason = code == 200 ? "OK" : code == 404 ? "Not Found" : code == 400 ? "Bad Request" : code == 405 ? "Method Not Allowed" : code == 413 ? "Payload Too Large" : code == 403 ? "Forbidden" : code == 429 ? "Too Many Requests" : "Error";
        String h = "HTTP/1.1 " + code + " " + reason + "\r\nContent-Type: " + type + "\r\nContent-Length: " + body.length
            + (code == 429 ? "\r\nRetry-After: 60" : "") + "\r\nCache-Control: " + (type.equals("image/webp") ? "private, max-age=604800" : "no-store") + "\r\nConnection: close\r\nX-Content-Type-Options: nosniff\r\nX-Frame-Options: DENY\r\nReferrer-Policy: no-referrer\r\n"
            + (type.startsWith("text/html") ? "Content-Security-Policy: default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; font-src 'self'; connect-src 'self'; img-src 'self' data:; frame-ancestors 'none'; base-uri 'none'; form-action 'none'\r\n" : "")
            + "\r\n";
        OutputStream o = c.getOutputStream();
        o.write(h.getBytes(StandardCharsets.ISO_8859_1));
        o.write(body);
        o.flush();
    }
}
