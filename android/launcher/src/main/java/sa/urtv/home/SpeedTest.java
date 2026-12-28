package sa.urtv.home;

// Adapted from talkies (https://github.com/rajupp/talkies, MIT, (c) 2026 TechPP) SpeedTest.java, see THIRD_PARTY_NOTICES.md.
// Adapted from Matinee (app/src/main/java/com/tcltv/sahne/system/SpeedTest.kt), MIT License,
// Copyright (c) 2026 Yiğit Can Polat. See THIRD_PARTY_NOTICES.md.

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.UnknownHostException;
import java.security.cert.CertPathValidatorException;
import java.security.cert.CertificateException;
import java.security.cert.CertificateExpiredException;
import java.security.cert.CertificateNotYetValidException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.net.ssl.SSLException;

/**
 * «سرعة النت»: download speed from Cloudflare's public speed-test endpoint, a bounded read of a few MB. When that fails in any way (R-1365: a line or a DNS
 * that refuses it) the same is asked, once, of the file our own updater fetches from GitHub, a part of it; nothing of it is kept. Nothing is uploaded and a
 * request carries nothing but what any HTTPS request does. Blocking: call it off the main thread (ControlCenter does), and cancel() from
 * any thread stops it at once (the panel closed). No Android in it (tests/SpeedTestRun.java runs it against a local server).
 */
final class SpeedTest {
    /** The one place the host is named. */
    static final String HOST = "speed.cloudflare.com";
    /** how many bytes the test asks for: a few MB, so a slow line is not held for long and a fast one finishes early */
    static final int BYTES = 6_000_000;
    static final long MEASURE_NANOS = 4_000_000_000L;
    static final int TIMEOUT_MS = 8000;
    /** one source at the most: a name with many addresses would wait TIMEOUT_MS at each of them */
    static final long SOURCE_MS = 21_000;
    /** a read that is cut or falls silent still gives a number once it brought this much */
    static final int ENOUGH = 300_000;
    /** the start of a line is slow (it feels its way up): not counted when at least REST bytes came after it, over REST_NANOS or longer */
    static final long WARM_NANOS = 500_000_000L, REST_NANOS = 300_000_000L;
    static final int REST = 1_000_000;
    /** the waiting thread looks at cancel() this often */
    static final int POLL_MS = 250;
    /** a TV whose clock stands before this app was made has a wrong clock (1 December 2026) */
    static final long BORN_MS = 1_796_083_200_000L;

    /** the kinds of failure, for the log and the report: fixed words, never an address (an answer's code follows ANSWER) */
    static final String NO_NAME = "no-name", NO_LINE = "no-connection", CLOCK = "clock", CERTIFICATE = "certificate", ANSWER = "answer-", CUT = "cut";

    static final class Failure extends IOException {
        final String kind;
        Failure(String kind, Throwable why) { super(kind, why); this.kind = kind; }
    }

    private volatile boolean cancelled;
    private volatile HttpURLConnection live;
    private volatile String first, second;   // how each source went: null not asked, "ok", or the kind of failure

    /** The thing to ask for: https, the host above, a bounded size. */
    static String url() { return "https://" + HOST + "/__down?bytes=" + BYTES; }

    /** …and the second: our home's own file at the updater's own address */
    static String secondUrl() { return sa.urtv.home.phone.UpdateRules.BASE + "urtv-home.apk"; }

    /** Stop now: the read in progress fails, and run() ends with a cancelled result. Safe to call at any time, more than once. */
    void cancel() {
        cancelled = true;
        drop();
    }

    private void drop() {
        HttpURLConnection c = live;
        if (c == null) return;
        // disconnect() can wait for a read that is blocked: never on the caller's thread (it may be the main one)
        Thread t = new Thread(c::disconnect, "speed-cancel");
        t.setDaemon(true);
        t.start();
    }

    boolean cancelled() { return cancelled; }

    /** how it went, in fixed words: «ok», «no-name.ok», «answer-403.cut» (the first source, then the second) */
    String how() { return first == null ? "none" : second == null ? first : first + "." + second; }

    /** what the person is told: 0 there is no internet, 1 the measuring place did not answer, 2 the TV's clock is wrong */
    static final int OFFLINE = 0, NO_ANSWER = 1, WRONG_CLOCK = 2;
    int reason() {
        if (CLOCK.equals(first) || CLOCK.equals(second)) return WRONG_CLOCK;
        return away(first) && away(second) ? OFFLINE : NO_ANSWER;
    }
    private static boolean away(String kind) { return NO_NAME.equals(kind) || NO_LINE.equals(kind); }

    /** Megabits per second: from the first source, or from the second when the first fails in any way. */
    double downloadMbps() throws IOException { return downloadMbps(url(), secondUrl()); }

    double downloadMbps(String one, String two) throws IOException {
        try {
            double v = downloadMbps(one);
            first = "ok";
            return v;
        } catch (IOException e) {
            if (cancelled) throw e;
            first = kind(e, System.currentTimeMillis());
        }
        try {
            double v = downloadMbps(two);
            second = "ok";
            return v;
        } catch (IOException e) {
            if (!cancelled) second = kind(e, System.currentTimeMillis());
            throw e;
        }
    }

    /**
     * Megabits per second from a URL (the test's own server uses this). Throws IOException when it fails, and when it was cancelled. The
     * download runs on a thread of its own and this thread only waits, looking at cancel() every POLL_MS: closing a connection under a
     * blocked read is not reliable on every Android, so a cancelled test returns at once and the reader ends by itself (disconnect, or its timeout).
     */
    double downloadMbps(String address) throws IOException {
        if (cancelled) throw new IOException("cancelled");
        final Object[] result = new Object[1];   // a Double, or an IOException
        final CountDownLatch done = new CountDownLatch(1);
        final long until = System.nanoTime() + SOURCE_MS * 1_000_000L;
        Thread reader = new Thread(() -> {
            try { result[0] = read(address); } catch (IOException | RuntimeException e) { result[0] = e instanceof IOException ? e : new IOException(e); }
            done.countDown();
        }, "speed-read");
        reader.setDaemon(true);
        reader.start();
        boolean late = false;
        try {
            while (!done.await(POLL_MS, TimeUnit.MILLISECONDS)) {
                if (cancelled) break;
                if (System.nanoTime() - until > 0) { late = true; break; }
            }
        } catch (InterruptedException e) {
            cancel();
        }
        if (cancelled) {
            cancel();   // the disconnect, off this thread
            throw new IOException("cancelled");
        }
        if (late) { drop(); throw new Failure(NO_LINE, null); }
        if (result[0] instanceof IOException) throw (IOException) result[0];
        return (Double) result[0];
    }

    private double read(String address) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        live = c;
        try {
            c.setConnectTimeout(TIMEOUT_MS);
            c.setReadTimeout(TIMEOUT_MS);
            c.setUseCaches(false);
            if (!address.contains("?bytes=")) c.setRequestProperty("Range", "bytes=0-" + (BYTES - 1));   // the second source's file is larger than what is asked of it
            if (cancelled) throw new IOException("cancelled");
            int code = c.getResponseCode();
            if (code / 100 != 2) throw new Failure(ANSWER + code, null);
            byte[] buf = new byte[64 * 1024];
            long total = 0, start = System.nanoTime(), last = start, warmTotal = 0, warmAt = 0;
            IOException cut = null;
            try (InputStream in = c.getInputStream()) {
                while (!cancelled && System.nanoTime() - start < MEASURE_NANOS && total < BYTES) {
                    int n = in.read(buf);
                    if (n < 0) { if (total < ENOUGH) cut = new IOException("short"); break; }   // hung up early, or a hotel's sign-in page in its place
                    total += n;
                    last = System.nanoTime();
                    if (warmAt == 0 && last - start >= WARM_NANOS) { warmAt = last; warmTotal = total; }
                }
            } catch (IOException e) {
                cut = e;
            }
            if (cancelled) throw new IOException("cancelled");
            if (cut != null && total < ENOUGH || total == 0) throw new Failure(CUT, cut);
            return mbps(total, last - start, warmTotal, warmAt == 0 ? 0 : warmAt - start);
        } finally {
            if (live == c) live = null;   // the second source may have begun
            c.disconnect();
        }
    }

    /** {@code nanos}: to the last byte that came, never the silence after it; {@code warmBytes} came in the first {@code warmNanos} (0: it was over before) */
    static double mbps(long bytes, long nanos, long warmBytes, long warmNanos) {
        if (warmNanos > 0 && bytes - warmBytes >= REST && nanos - warmNanos >= REST_NANOS) { bytes -= warmBytes; nanos -= warmNanos; }
        return bytes * 8 / (Math.max(nanos, 1_000_000L) / 1e9) / 1_000_000;
    }

    /** what went wrong, as one of the words above */
    static String kind(Throwable e, long nowMs) {
        boolean ssl = false;
        int deep = 0;
        for (Throwable t = e; t != null && deep++ < 12; t = t.getCause()) {
            if (t instanceof Failure) return ((Failure) t).kind;
            if (t instanceof UnknownHostException) return NO_NAME;
            if (t instanceof CertificateExpiredException || t instanceof CertificateNotYetValidException) return CLOCK;
            if (t instanceof CertPathValidatorException) {
                CertPathValidatorException.Reason r = ((CertPathValidatorException) t).getReason();
                if (r == CertPathValidatorException.BasicReason.EXPIRED || r == CertPathValidatorException.BasicReason.NOT_YET_VALID) return CLOCK;
            }
            if (t instanceof SSLException || t instanceof CertificateException || t instanceof CertPathValidatorException) ssl = true;
        }
        if (ssl) return nowMs < BORN_MS ? CLOCK : CERTIFICATE;
        return NO_LINE;   // refused, no way there, or no answer in time
    }
}
