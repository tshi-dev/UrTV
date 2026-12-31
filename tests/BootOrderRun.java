package sa.urtv.home.setup;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** tests/boot_goasync_test.py, R-1467: the real SetupBootReceiver over stand-ins that write down who asked, and on which thread */
public final class BootOrderRun {
    static final List<String> LOG = new ArrayList<>();
    static final CountDownLatch GO = new CountDownLatch(1), DONE = new CountDownLatch(1);
    static volatile boolean bad;
    static Thread screen;

    static void say(String what) { synchronized (LOG) { LOG.add(what + (Thread.currentThread() == screen ? "@screen" : "@" + Thread.currentThread().getName())); } }
    static void check(String name, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + name + (ok ? "" : "  -> " + LOG)); }

    public static void main(String[] a) throws Exception {
        screen = Thread.currentThread();
        bad = a.length > 0;   // a look that throws what nobody caught: the broadcast still ends
        if (bad) Thread.setDefaultUncaughtExceptionHandler((t, e) -> { });
        android.content.BroadcastReceiver.ended = () -> { say("finish"); DONE.countDown(); };
        new SetupBootReceiver().onReceive(new android.content.Context(), null);
        // the first look waits for GO: onReceive must have come back without it, and the broadcast must still be held
        synchronized (LOG) { check((bad ? "a look that fails: " : "") + "onReceive comes back while the first look is still at work, and the broadcast is held", !LOG.toString().contains("finish") && !LOG.toString().contains("@screen") && LOG.size() <= 1); }
        check((bad ? "a look that fails: " : "") + "R-1764: a time is set for the end, under Android's 60 s", android.os.Handler.after > 0 && android.os.Handler.after < 60_000);
        if (a.length > 1) {   // the first look does not come back in time
            android.os.Handler.what.run();
            boolean ended = DONE.await(1, TimeUnit.SECONDS);
            GO.countDown();
            Thread.sleep(500);
            String l; synchronized (LOG) { l = LOG.toString(); }
            check("R-1764: a boot whose work takes longer: the broadcast ends in time, once", ended && l.split("finish").length == 2);
            return;
        }
        GO.countDown();
        boolean ended = DONE.await(10, TimeUnit.SECONDS);
        Thread.sleep(200);
        String l; synchronized (LOG) { l = LOG.toString(); }
        if (bad) { check("a look that fails: the broadcast still ends, once", ended && l.split("finish").length == 2); return; }
        check("the same order on one thread: the home's own guard first, the give-back last", l.replace("@setup-boot", "").equals("[guard, watch, role, reapply, saver, bootHome, resume, rearm, attempt, finish]") && !l.contains("@screen"));
        check("the broadcast ends once, after the last of them", ended && l.split("finish").length == 2);
    }
}
