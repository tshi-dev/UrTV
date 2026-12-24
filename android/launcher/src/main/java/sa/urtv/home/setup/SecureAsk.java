package sa.urtv.home.setup;

import android.content.Context;
import android.os.SystemClock;

/**
 * R-712: «تصفية المواقع (DNS)» without a computer. The person pressed its switch (the family PIN first where one is set), so the TV is asked for WRITE_SECURE_SETTINGS over this
 * app's own adb; the TV may ask «السماح بتصحيح USB؟» first. Only from that press: the setup never gives it (docs/FEATURES.md says so). «تراجع» leaves it: without it a filter that
 * is on could not be turned off on the TV. One at a time, whichever page asks, and never while the setup runs.
 */
public final class SecureAsk {
    private SecureAsk() { }

    public static final int GIVEN = 0, REFUSED = 1, NO_ADB = 2, NOT_ALLOWED = 3, BUSY = 4;

    public interface Answer { void came(int what); }

    private static boolean asking;
    private static long since, closedAt;   // the TV's question: when it came, when our page had the keys again
    private static boolean covered;

    public static synchronized boolean asking() { return asking; }

    /** the page that asked lost the keys (the TV's question is over it) or has them again */
    public static synchronized void focus(boolean has) {
        if (since == 0) return;
        if (!has) { covered = true; closedAt = 0; }
        else if (covered && closedAt == 0) closedAt = SystemClock.elapsedRealtime();
    }

    /** as the setup's page (SetupRunner.promptCancelled): the question was closed and no answer came, or it never came */
    private static synchronized boolean cancelled() {
        long now = SystemClock.elapsedRealtime();
        return since > 0 && (closedAt > 0 ? now - closedAt >= SetupRunner.CANCEL_GRACE_MS : !covered && now - since >= SetupRunner.NO_DIALOG_MS);
    }

    private static synchronized void waiting() { since = SystemClock.elapsedRealtime(); closedAt = 0; covered = false; }

    /** false: one is under way already. The answer comes on a thread of its own. */
    public static boolean start(Context c, final Answer answer) {
        synchronized (SecureAsk.class) {
            if (asking) return false;
            asking = true;
            since = 0;
        }
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            int what = NO_ADB;
            try {
                what = ask(app);
            } finally {
                synchronized (SecureAsk.class) { asking = false; since = 0; }
                answer.came(what);
            }
        }, "secure-ask").start();
        return true;
    }

    private static int ask(final Context app) {
        if (SetupRunner.get().running()) return BUSY;
        try (SetupSession s = SetupSession.openAny(app, 60_000, new AdbClient.Approval() {
            @Override public void waiting() { SecureAsk.waiting(); SaverHold.begin(app); }   // (first the time: the hold writes to the disk) no screensaver over the TV's question
            @Override public boolean cancelled() { return SecureAsk.cancelled() || SetupRunner.get().running(); }   // the setup was started meanwhile: it has the TV's question now
        }, line -> { })) {
            return s.run("pm grant " + app.getPackageName() + " android.permission.WRITE_SECURE_SETTINGS").code == 0 ? GIVEN : REFUSED;
        } catch (Exception e) {
            String m = String.valueOf(e.getMessage());
            return AdbClient.cancelled(m) || m.startsWith(AdbClient.NOT_ACCEPTED) ? NOT_ALLOWED : NO_ADB;
        } finally {
            SaverHold.end();
        }
    }
}
