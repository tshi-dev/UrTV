package sa.urtv.home.phone;

import java.io.*;
import java.net.*;
import java.nio.file.Files;
import java.util.*;

/** R-1670: ApkFetch against a server that breaks (tests/apk_fetch_test.py). */
public class ApkFetchRun {
    static int bad;
    static void is(String n, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + n); if (!ok) bad++; }

    static byte[] body = new byte[900_000];
    static final List<String> asked = Collections.synchronizedList(new ArrayList<>());
    static final List<Long> slept = new ArrayList<>();
    static long sum;
    static int waits;

    interface Answer { void to(int nr, long from, OutputStream o) throws IOException; }

    static void head(OutputStream o, String line, String... more) throws IOException {
        StringBuilder b = new StringBuilder("HTTP/1.1 " + line + "\r\nConnection: close\r\n");
        for (String m : more) b.append(m).append("\r\n");
        o.write(b.append("\r\n").toString().getBytes("US-ASCII"));
    }

    static void part(OutputStream o, byte[] d, long from, int bytes, String tag) throws IOException {
        if (from == 0) head(o, "200 OK", "Content-Length: " + d.length, "ETag: " + tag);
        else head(o, "206 Partial Content", "Content-Length: " + (d.length - from), "Content-Range: bytes " + from + "-" + (d.length - 1) + "/" + d.length, "ETag: " + tag);
        o.write(d, (int) from, Math.min(bytes, d.length - (int) from));
        o.flush();
    }

    static Object run(Answer a, long max) throws Exception {
        asked.clear(); slept.clear(); sum = 0; waits = 0;
        try (ServerSocket s = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
            Thread t = new Thread(() -> {
                int nr = 0;
                while (true) {
                    try (Socket c = s.accept()) {
                        BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "US-ASCII"));
                        String l, range = "", ifr = "";
                        while ((l = r.readLine()) != null && !l.isEmpty()) {
                            if (l.startsWith("Range: ")) range = l.substring(7);
                            if (l.startsWith("If-Range: ")) ifr = l.substring(10);
                        }
                        asked.add(range + "|" + ifr);
                        long from = range.isEmpty() ? 0 : Long.parseLong(range.replaceAll("[^0-9]", ""));
                        try { a.to(nr++, from, c.getOutputStream()); } catch (IOException ignored) { }
                    } catch (IOException e) { return; }
                }
            });
            t.setDaemon(true);
            t.start();
            File f = File.createTempFile("apk", ".bin");
            try {
                boolean ok = ApkFetch.get("http://127.0.0.1:" + s.getLocalPort() + "/x.apk", f, max, new ApkFetch.Watcher() {
                    @Override public void bytes(int n) { sum += n; }
                    @Override public void waiting(boolean on) { if (on) waits++; }
                    @Override public void sleep(long ms) { slept.add(ms); }
                });
                return ok ? Files.readAllBytes(f.toPath()) : null;
            } finally { f.delete(); }
        }
    }

    public static void main(String[] x) throws Exception {
        new Random(4).nextBytes(body);
        long max = 80_000_000L;
        byte[] got = (byte[]) run((nr, from, o) -> part(o, body, from, body.length, "\"a\""), max);
        is("a good line: one request, the whole file", Arrays.equals(got, body) && asked.size() == 1 && slept.isEmpty() && sum == body.length);

        got = (byte[]) run((nr, from, o) -> part(o, body, from, 100_000, "\"a\""), max);
        is("a line that breaks every 100 KB: the same file, byte for byte", Arrays.equals(got, body));
        is("nothing is asked for twice, and the bar never runs over", sum == body.length && asked.size() == 9 && asked.get(1).equals("bytes=100000-|\"a\""));
        is("after new bytes the wait is the short one again", new HashSet<>(slept).equals(Collections.singleton(ApkFetch.WAITS[0])));

        got = (byte[]) run((nr, from, o) -> { if (nr == 0) part(o, body, 0, 300_000, "\"a\""); else if (nr < 5) part(o, body, from, 0, "\"a\""); else part(o, body, from, body.length, "\"a\""); }, max);
        is("four dead tries in the middle, then the line is back", Arrays.equals(got, body) && slept.size() == 5 && slept.get(4) > slept.get(0));

        got = (byte[]) run((nr, from, o) -> { if (nr == 0) part(o, body, 0, 300_000, "\"a\""); else o.close(); }, max);
        is("a line that does not come back: it ends, after about two minutes", got == null && slept.size() == ApkFetch.TRIES && slept.stream().mapToLong(v -> v).sum() >= 120_000);

        byte[] other = new byte[700_000];
        new Random(9).nextBytes(other);
        got = (byte[]) run((nr, from, o) -> { if (nr == 0) part(o, body, 0, 300_000, "\"a\""); else part(o, other, 0, other.length, "\"b\""); }, max);
        is("a new release meanwhile: from the start, never two halves", Arrays.equals(got, other) && sum == other.length);

        got = (byte[]) run((nr, from, o) -> { if (nr == 0) part(o, body, 0, 300_000, "\"a\""); else if (nr == 1) head(o, "416 Range Not Satisfiable"); else part(o, body, from, body.length, "\"a\""); }, max);
        is("a server that cannot give the rest: from the start", Arrays.equals(got, body) && sum == body.length);

        got = (byte[]) run((nr, from, o) -> { if (nr < 2) head(o, "503 Busy", "Content-Length: 0"); else part(o, body, from, body.length, "\"a\""); }, max);
        is("a busy server is asked again", Arrays.equals(got, body) && slept.size() == 2);
        got = (byte[]) run((nr, from, o) -> head(o, "404 Not Found", "Content-Length: 0"), max);
        is("a file that is not there: no at once", got == null && asked.size() == 1 && slept.isEmpty());
        got = (byte[]) run((nr, from, o) -> part(o, body, from, body.length, "\"a\""), 500_000);
        is("a file that is too big is refused", got == null && slept.isEmpty());

        is("a wrong place is not joined", !ApkFetch.continues("bytes 50-99/100", 5) && ApkFetch.continues("bytes 50-99/100", 50) && !ApkFetch.continues(null, 5));
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
    }
}
