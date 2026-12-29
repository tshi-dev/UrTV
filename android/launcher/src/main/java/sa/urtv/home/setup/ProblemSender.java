package sa.urtv.home.setup;

import android.content.Context;
import android.os.Build;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.atomic.AtomicBoolean;

/** Android's side of {@link ProblemReport}: the TV's line, the sending. One report waits at a time; it goes at the end of a run and at the next openings of the setup's page. */
final class ProblemSender {
    private ProblemSender() { }

    static final String URL = "https://c.urtv.tv/r";
    private static final AtomicBoolean BUSY = new AtomicBoolean();

    static String tv() {
        return Build.MANUFACTURER + " " + Build.MODEL + " (" + Build.DEVICE + "), Android " + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + "), firmware " + Build.DISPLAY;
    }

    /** a run ended or was found cut: kept when something went wrong and the person said yes, then sent; not on the UI thread */
    static void note(Context c, String wrong, boolean whole) {
        FileStore s = new FileStore(c);
        if (wrong.isEmpty() || !ProblemReport.allowed(s)) return;
        SetupHook.lookStock(c);   // R-1446
        long now = System.currentTimeMillis();
        String number = String.valueOf(10_000_000 + new java.security.SecureRandom().nextInt(90_000_000));
        String version = sa.urtv.home.BuildConfig.MARKETING + " (build " + sa.urtv.home.BuildConfig.VERSION_CODE + ")";
        try { ProblemReport.keep(s, wrong, ProblemReport.text(s, wrong, tv(), version, now, whole), number, now); } catch (IOException ignored) { return; }
        send(c);
    }

    /** the setup's page is open: a run that our app was closed under is said, and what still waits goes */
    static void opened(Context c) {
        final Context app = c.getApplicationContext();
        if (SetupRunner.get().running()) return;
        Thread t = new Thread(() -> {
            FileStore s = new FileStore(app);
            if (!ProblemReport.allowed(s)) return;
            String cut = ProblemReport.cutIn(s);
            if (!cut.isEmpty() && !SetupRunner.get().running()) note(app, "- our app was closed in " + cut + "\n", false);
            else send(app);
        }, "problem-report");
        t.setDaemon(true); t.start();
    }

    private static void send(Context c) {
        FileStore s = new FileStore(c);
        String[] w = ProblemReport.allowed(s) ? ProblemReport.waiting(s) : null;
        if (w == null || !BUSY.compareAndSet(false, true)) return;
        try { ProblemReport.answered(s, w, post(ProblemReport.body(w[0], w[1]), () -> still(s, w[0]))); } catch (IOException | RuntimeException ignored) { } finally { BUSY.set(false); }
    }

    /** asked once more with the line open, just before a word goes: a «no» said meanwhile, or another report in its place, and nothing is sent */
    private static boolean still(FileStore s, String number) { String[] now = ProblemReport.allowed(s) ? ProblemReport.waiting(s) : null; return now != null && now[0].equals(number); }

    private static int post(String body, java.util.function.BooleanSupplier still) {
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(URL).openConnection();
            sa.urtv.home.NetLog.count(String.valueOf(con.getURL()));
            byte[] b = body.getBytes("UTF-8");
            con.setConnectTimeout(8000); con.setReadTimeout(8000);
            con.setInstanceFollowRedirects(false); con.setUseCaches(false);
            con.setRequestMethod("POST"); con.setDoOutput(true); con.setFixedLengthStreamingMode(b.length);
            con.setRequestProperty("Content-Type", "application/json");
            con.setRequestProperty("User-Agent", "urtv/2 (Android TV)");
            con.connect();
            if (!still.getAsBoolean()) return -1;
            try (java.io.OutputStream o = con.getOutputStream()) { o.write(b); }
            return con.getResponseCode();
        } catch (IOException | RuntimeException e) {
            return -1;
        } finally {
            if (con != null) con.disconnect();
        }
    }
}
