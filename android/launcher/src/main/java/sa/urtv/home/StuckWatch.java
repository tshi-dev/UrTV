package sa.urtv.home;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * R-714: the thread that notices when the page in front has stopped (StuckRule). Android itself says so only after a key, with a question many TVs do not show, and then waits for an answer: the
 * person had a dead picture and nothing to press. The process is ended after it was written down (CrashLoopStore.stuck), and Android opens the home again by itself. It sleeps while
 * no page of ours is in front.
 */
final class StuckWatch {
    private StuckWatch() { }

    private static final Object BELL = new Object();
    private static volatile int asked, answered;

    /** a page came or went (Front) */
    static void ring() { synchronized (BELL) { BELL.notifyAll(); } }

    static void start(Context c) {
        final Context app = c.getApplicationContext();
        Thread t = new Thread(() -> { try { watch(app); } catch (InterruptedException ignored) { } }, "stuck-watch");
        t.setDaemon(true);
        t.start();
    }

    private static void watch(Context app) throws InterruptedException {
        final Handler main = new Handler(Looper.getMainLooper());
        final StuckRule rule = new StuckRule();
        began(app, main);
        int was = 0;
        while (true) {
            int page;
            synchronized (BELL) { while ((page = Front.page()) == 0) { was = 0; BELL.wait(); } }
            if (page != was) { rule.reset(); was = page; }
            if (answered == asked) { final int n = ++asked; main.post(() -> answered = n); }
            long from = SystemClock.uptimeMillis();
            Thread.sleep(StuckRule.TICK_MS);
            long now = SystemClock.uptimeMillis();
            if (Front.page() != page) continue;
            boolean home = Front.home();
            int r = rule.tick(answered == asked, !home || CrashLoopStore.hasDrawn(), CrashLoopStore.suspect(), sa.urtv.home.setup.SetupHook.setupRunning(), now - from, now);
            if (r == StuckRule.FINE) continue;
            if (!NetGateAndroid.displayOn(app) || android.os.Debug.isDebuggerConnected()) { rule.reset(); continue; }
            end(app, r, r == StuckRule.STUCK ? now - rule.since() : StuckRule.NO_PICTURE * StuckRule.TICK_MS, home);   // R-759: dark for as long as it was looked at: counted from its end, a start on a slow TV was «a late one» and got no page
        }
    }

    /** the start of the process itself, before any page of ours is there: a main thread that hangs in it never gets to one */
    private static void began(Context app, Handler main) throws InterruptedException {
        final int n = ++asked;
        main.post(() -> answered = n);
        for (int silent = 0; answered != n && Front.page() == 0; ) {
            long from = SystemClock.uptimeMillis();
            Thread.sleep(StuckRule.TICK_MS);
            if (SystemClock.uptimeMillis() - from > StuckRule.TICK_MS + StuckRule.LATE_MS || ++silent < StuckRule.START_LIMIT) continue;
            if (!NetGateAndroid.displayOn(app) || android.os.Debug.isDebuggerConnected()) { silent = 0; continue; }
            if (answered != n && Front.page() == 0) end(app, StuckRule.NO_START, silent * StuckRule.TICK_MS, CrashLoopStore.asked);
        }
    }

    private static void end(final Context app, final int why, final long ago, final boolean home) throws InterruptedException {
        try { android.util.Log.w("UrTVCrash", (why == StuckRule.STUCK ? "the page in front stopped answering " + ago / 1000 + " s ago" : why == StuckRule.NO_START ? "the start stopped before any page" : "the home never drew") + "; started again. " + where()); } catch (RuntimeException ignored) { }
        Thread w = new Thread(() -> { if (why == StuckRule.NO_START && !home) CrashLoopStore.crash(app); else CrashLoopStore.stuck(app, ago, home); CrashLoopStore.sign(app); }, "stuck-write");   // on a thread of its own: a disk that does not answer must not keep the dead picture up
        w.start();
        w.join(2_000);
        if (why == StuckRule.NO_START || home && CrashLoopStore.safe(app)) {   // R-754: straight to the page that says what happens, not to one more dark start
            Thread p = new Thread(() -> CrashLoopStore.page(app, LightStart.on()), "stuck-page");   // as the write: an Android that does not answer must not keep the dead picture up
            p.start();
            p.join(3_000);
        }
        android.os.Process.killProcess(android.os.Process.myPid());
        Thread.sleep(10_000);
    }

    /** where the page's thread stands: class and method names only */
    private static String where() {
        StringBuilder b = new StringBuilder();
        int n = 0;
        for (StackTraceElement e : Looper.getMainLooper().getThread().getStackTrace()) {
            if (n++ == 12) break;
            b.append(n == 1 ? "" : " < ").append(e.getClassName()).append('.').append(e.getMethodName()).append(':').append(e.getLineNumber());
        }
        return b.toString();
    }
}
