package sa.urtv.home;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;

/**
 * For tests/control_center_test.py: SpeedTest against a server of its own on this machine (nothing leaves it). Prints «ok NAME» or «FAIL NAME».
 */
public final class SpeedTestRun {
    private static int failed;

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "ok " : "FAIL ") + name);
        if (!ok) failed++;
    }

    private static boolean tells(String one, String two, String how, int reason) {
        SpeedTest t = new SpeedTest();
        try { t.downloadMbps(one, two); return false; } catch (IOException e) { return t.how().equals(how) && t.reason() == reason; }
    }

    public static void main(String[] args) throws Exception {
        HttpServer srv = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        srv.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
        srv.createContext("/fast", ex -> {
            byte[] body = new byte[SpeedTest.BYTES];
            ex.sendResponseHeaders(200, body.length);
            try (OutputStream o = ex.getResponseBody()) { o.write(body); }
        });
        srv.createContext("/bad", ex -> { ex.sendResponseHeaders(500, -1); ex.close(); });
        srv.createContext("/slow", ex -> {   // a few bytes, then silence: only cancel() ends it before the read timeout
            ex.sendResponseHeaders(200, 0);
            try (OutputStream o = ex.getResponseBody()) {
                o.write(new byte[1024]);
                o.flush();
                Thread.sleep(20_000);
            } catch (Exception ignored) { }
        });
        final String[] range = {null};
        srv.createContext("/file", ex -> {   // the second source: the updater's file, larger than what is asked of it, behind a redirect as at GitHub
            range[0] = ex.getRequestHeaders().getFirst("Range");
            ex.sendResponseHeaders(206, 0);
            try (OutputStream o = ex.getResponseBody()) { for (int i = 0; i < 200; i++) o.write(new byte[100_000]); } catch (IOException ignored) { }
        });
        srv.createContext("/release", ex -> { ex.getResponseHeaders().add("Location", "/file"); ex.sendResponseHeaders(302, -1); ex.close(); });
        srv.createContext("/refused", ex -> { ex.sendResponseHeaders(403, -1); ex.close(); });
        srv.createContext("/busy", ex -> { ex.sendResponseHeaders(429, -1); ex.close(); });
        srv.createContext("/silent", ex -> {   // enough of it, then not a byte more
            ex.sendResponseHeaders(200, SpeedTest.BYTES);
            try { OutputStream o = ex.getResponseBody(); o.write(new byte[400_000]); o.flush(); Thread.sleep(SpeedTest.TIMEOUT_MS + 4000); } catch (Exception ignored) { }
            ex.close();
        });
        java.net.ServerSocket cutter = new java.net.ServerSocket(0, 8, java.net.InetAddress.getByName("127.0.0.1"));   // promises BYTES, sends the number in the address and hangs up
        Thread cuts = new Thread(() -> {
            while (true) try (java.net.Socket s = cutter.accept()) {
                String line = new java.io.BufferedReader(new java.io.InputStreamReader(s.getInputStream())).readLine();
                int n = Integer.parseInt(line.replaceAll("^GET /(\\d+).*", "$1"));
                s.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Length: " + SpeedTest.BYTES + "\r\n\r\n").getBytes("US-ASCII"));
                s.getOutputStream().write(new byte[n]);
                s.getOutputStream().flush();
                s.shutdownOutput();
                Thread.sleep(150);
            } catch (Exception e) { if (cutter.isClosed()) return; }
        });
        cuts.setDaemon(true);
        cuts.start();
        srv.start();
        String cut = "http://127.0.0.1:" + cutter.getLocalPort() + "/";
        String base = "http://127.0.0.1:" + srv.getAddress().getPort();
        try {
            check("the host is one constant, https, and the size is a few MB",
                    SpeedTest.url().equals("https://" + SpeedTest.HOST + "/__down?bytes=" + SpeedTest.BYTES) && SpeedTest.BYTES >= 1_000_000 && SpeedTest.BYTES <= 20_000_000);
            double mbps = new SpeedTest().downloadMbps(base + "/fast");
            check("a download gives a positive speed", mbps > 0 && !Double.isInfinite(mbps));
            try { new SpeedTest().downloadMbps(base + "/bad"); check("an HTTP error is an IOException", false); }
            catch (IOException e) { check("an HTTP error is an IOException", e.getMessage().contains("500")); }
            SpeedTest before = new SpeedTest();
            before.cancel();
            try { before.downloadMbps(base + "/fast"); check("cancelled before it starts: nothing is requested", false); }
            catch (IOException e) { check("cancelled before it starts: nothing is requested", before.cancelled()); }
            SpeedTest running = new SpeedTest();
            long[] took = new long[1];
            Thread t = new Thread(() -> {
                long start = System.nanoTime();
                try { running.downloadMbps(base + "/slow"); } catch (IOException ignored) { }
                took[0] = (System.nanoTime() - start) / 1_000_000;
            });
            t.start();
            Thread.sleep(600);
            running.cancel();
            t.join(3000);
            check("cancel() ends a running read at once (well before the read timeout)", !t.isAlive() && took[0] < 3000 && running.cancelled());
            running.cancel();
            check("cancel() twice is harmless", true);

            // R-1365: a line that refuses the first source, a cut, a wrong clock
            check("the second source is the updater's own file at the updater's own address", SpeedTest.secondUrl().equals(sa.urtv.home.phone.UpdateRules.BASE + "urtv-home.apk") && sa.urtv.home.phone.UpdateRules.isReleaseUrl(SpeedTest.secondUrl()));
            SpeedTest t1 = new SpeedTest();
            check("the first source answers: the second is not asked", t1.downloadMbps(base + "/fast", base + "/release") > 0 && t1.how().equals("ok") && range[0] == null);
            String none = "http://no-such-name.invalid/", shut;
            try (java.net.ServerSocket s = new java.net.ServerSocket(0)) { shut = "http://127.0.0.1:" + s.getLocalPort() + "/"; }
            String[][] ways = {{base + "/refused", "answer-403"}, {base + "/busy", "answer-429"}, {none, "no-name"}, {shut, "no-connection"}, {cut + "100000", "cut"}};
            for (String[] w : ways) {
                SpeedTest t2 = new SpeedTest();
                range[0] = null;
                double v = t2.downloadMbps(w[0], base + "/release");
                check(w[1] + " at the first: the number comes from the second, through its redirect, a part of the file only", v > 0 && t2.how().equals(w[1] + ".ok") && ("bytes=0-" + (SpeedTest.BYTES - 1)).equals(range[0]));
            }
            SpeedTest t3 = new SpeedTest();
            check("cut after 1 MB: what came is a number, no second try", t3.downloadMbps(cut + "1000000", base + "/bad") > 0 && t3.how().equals("ok"));
            long began = System.nanoTime();
            double quiet = new SpeedTest().downloadMbps(base + "/silent");
            check("silent after 400 KB: a number once the read gives up, and the silence is not counted in it", quiet > 3 && System.nanoTime() - began > 7_000_000_000L);
            check("both fail: which kinds, in fixed words, and what the person is told", tells(none, shut, "no-name.no-connection", SpeedTest.OFFLINE) && tells(shut, base + "/refused", "no-connection.answer-403", SpeedTest.NO_ANSWER)
                    && tells(cut + "5", cut + "7", "cut.cut", SpeedTest.NO_ANSWER) && tells(base + "/bad", none, "answer-500.no-name", SpeedTest.NO_ANSWER));
            SpeedTest gone = new SpeedTest();
            Thread stop = new Thread(() -> { try { Thread.sleep(500); } catch (InterruptedException ignored) { } gone.cancel(); });
            stop.start();
            range[0] = null;
            try { gone.downloadMbps(base + "/slow", base + "/release"); check("closed while it measures: the second is not asked", false); }
            catch (IOException e) { check("closed while it measures: the second is not asked", range[0] == null && gone.how().equals("none")); }
            long now = SpeedTest.BORN_MS + 1, old = 0;
            javax.net.ssl.SSLHandshakeException plain = new javax.net.ssl.SSLHandshakeException("x"), dated = new javax.net.ssl.SSLHandshakeException("x"), path = new javax.net.ssl.SSLHandshakeException("x");
            dated.initCause(new java.security.cert.CertificateException(new java.security.cert.CertificateNotYetValidException("x")));
            path.initCause(new java.security.cert.CertPathValidatorException("x", null, null, -1, java.security.cert.CertPathValidatorException.BasicReason.EXPIRED));
            check("a certificate that is not valid today, or any refused one on a TV that stands years back: the clock; else the certificate",
                    SpeedTest.kind(dated, now).equals("clock") && SpeedTest.kind(path, now).equals("clock") && SpeedTest.kind(plain, old).equals("clock") && SpeedTest.kind(plain, now).equals("certificate"));
            check("a wait that is over is no connection", SpeedTest.kind(new java.net.SocketTimeoutException("x"), now).equals("no-connection"));
            long s = 1_000_000_000L;
            check("the line's slow start is not counted when enough came after it", Math.abs(SpeedTest.mbps(5_250_000, 2 * s, 250_000, s) - 40) < 0.01);
            check("…and is when little came after it, or it was over at once", Math.abs(SpeedTest.mbps(1_000_000, 4 * s, 200_000, s) - 2) < 0.01 && Math.abs(SpeedTest.mbps(6_000_000, s / 10, 0, 0) - 480) < 0.01);
            check("three different sentences for the three", !ControlText.speedFailed(0).equals(ControlText.speedFailed(1)) && ControlText.speedFailed(SpeedTest.WRONG_CLOCK).equals("ساعة التلفزيون غلط"));
        } finally {
            srv.stop(0);
        }
        System.exit(failed == 0 ? 0 : 1);
    }
}
