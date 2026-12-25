package sa.urtv.screensaver;

import android.os.Handler;
import android.os.Looper;

/**
 * 4.4 the safety net: a screen of ours whose main thread is stuck stays as it is, black or frozen, until a key is pressed, and the key waits too. While such a screen
 * is up a thread hands the main thread one small look every SaverNetRule.LOOK_MS; three in a row not taken: this process ends, Android closes its screen and the TV's
 * home is there again. Counted in looks, not in time, so a TV that slept is not taken for a stuck one.
 */
final class MainWatch {
    private final Runnable look;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile boolean taken = true;
    private volatile Thread thread;

    /** look: what the main thread does at each look (nothing is fine) */
    MainWatch(Runnable look) { this.look = look; }

    void start() {
        stop();
        taken = true;
        Thread t = new Thread(this::run, "main-watch");
        t.setDaemon(true);
        thread = t;
        t.start();
    }

    void stop() { Thread t = thread; thread = null; if (t != null) t.interrupt(); }

    private void run() {
        int missed = 0;
        while (thread == Thread.currentThread()) {
            try { Thread.sleep(SaverNetRule.LOOK_MS); } catch (InterruptedException e) { return; }
            if (thread != Thread.currentThread()) return;
            if (taken) {
                missed = 0;
                taken = false;
                ui.post(() -> { taken = true; if (thread != null) look.run(); });
            } else if (++missed >= SaverNetRule.STUCK) {
                StringBuilder at = new StringBuilder();
                StackTraceElement[] st = new ShortAsk<StackTraceElement[]>().ask(() -> Looper.getMainLooper().getThread().getStackTrace(), 2000);   // where, for a report: never what the end waits for
                for (int i = 0; st != null && i < Math.min(8, st.length); i++) at.append(i > 0 ? " < " : "").append(st[i].getClassName()).append('.').append(st[i].getMethodName());
                android.util.Log.e("UrTVSaver", "net: the main thread is stuck, this app ends itself: " + at);
                android.os.Process.killProcess(android.os.Process.myPid());
                return;
            }
        }
    }
}
