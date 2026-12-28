package sa.urtv.home.setup;

import android.content.Context;
import android.os.SystemClock;

/**
 * 4.4: the remote did not prove itself, or the person says it is dead: this TV goes back to its own home. Runs in the rescue's own process (HomeStateProvider, the alarm's
 * SetupRevertReceiver, RescueBootReceiver), so a home of ours that hangs cannot hold it. In this order, each outside call on a thread of its own, so a stuck one never
 * holds the next:
 * 1. FAILED was written before anything here (HomeBook: with the next alarm set first, so a rescue that is killed at any point is called again): from here every Home press that reaches our home is passed on (HomeDoor), and nothing takes Home again until the person starts a new trial;
 * 2. the add-on drops its key filter, watch and catch;
 * 3. the TV's own home is opened (that also wakes a maker's remote helper that only it starts); a home of ours that hangs is ended first;
 * 4. over the TV's adb, when it answers: Home given back and read back, the apps our setup turned off on again (SetupRecovery, with its retries).
 */
final class Rescue {
    private Rescue() { }

    private static final String TAG = "UrTVRescue";
    /** a receiver may work for 60 s; the rescue's receivers end before that, whatever does not answer. What is not done by then is the next alarm's (it is set before each try) */
    static final int ADB_MS = 45_000;

    private static volatile boolean opened;

    /** R-1035: the give-back over the TV's adb that runs now; null: none. A second press must not begin it again: each beginning ends the one before (HomeSwitch: the state it was started for is gone) */
    private static volatile Object working;
    private static volatile long workingAt;
    private static volatile boolean asking;
    /** longer than any give-back takes; one that hangs in another app's process must not hold the button for ever */
    private static final long WORKS_MS = 180_000;
    static boolean working() { return working != null && SystemClock.elapsedRealtime() - workingAt < WORKS_MS; }
    /** ... and it may bring the TV's own question */
    static boolean asking() { return asking && working(); }

    /** R-1035: how long the next give-back may wait for «السماح» on the TV's own question; 0: it never asks. Set only by a person's press on RescueActivity (the same process) */
    static volatile int askMs;

    /** what a word of HomeBook asks for. True: this is the rescue. LATER (its alarm is set): nothing is written yet, so only what needs no state: the add-on told, the TV's home opened once */
    static boolean on(final Context c, HomeBook.Due due, boolean byHome, Runnable done) {
        if (due == HomeBook.Due.RESCUE) { HomeStateProvider.changed(c); go(c, byHome, done); return true; }
        if (due == HomeBook.Due.LATER) {
            tellAddon(c);
            if (byHome || !opened && !HomeState.read(c).mayAnswer()) {
                opened = true;
                aside(c);   // R-669: the state still says yes, so the add-on would bring ours back over it
                openStock(c);
            }
        }
        if (done != null) done.run();
        return false;
    }

    /** {@code byHome}: our own screen asked for it (it is alive). {@code done}: run once, after the last step or its time limit */
    private static void go(final Context c, final boolean byHome, final Runnable done) {
        final Context app = c.getApplicationContext() != null ? c.getApplicationContext() : c;
        android.util.Log.w(TAG, "rescue: failed is written");
        try { new FileStore(app).put(SetupEngine.HOME_WANTED, ""); } catch (java.io.IOException ignored) { }
        tellAddon(app);
        final Thread open = thread("rescue-open", new Runnable() { @Override public void run() {
            openStock(app);
            if (byHome) return;
            endHome(app);
            SystemClock.sleep(1500);
            openStock(app);
        } });
        final int ask = askMs;
        askMs = 0;
        final Object mine = new Object();
        workingAt = SystemClock.elapsedRealtime();
        asking = ask > 0;
        working = mine;
        final Thread adb = thread("rescue-adb", new Runnable() { @Override public void run() {
            try {
                join(open, 5000);
                SetupRecovery.attempt(app, ask, new SetupEngine.Out() { @Override public void line(String text) { } });
            } finally { if (working == mine) working = null; }
        } });
        if (done != null) thread("rescue-end", new Runnable() { @Override public void run() { join(adb, ADB_MS); done.run(); } });
    }

    private static Thread thread(String name, final Runnable r) {
        Thread t = new Thread(new Runnable() { @Override public void run() { try { r.run(); } catch (RuntimeException e) { android.util.Log.w(TAG, "rescue: a step failed"); } } }, name);
        t.start();
        return t;
    }

    private static void join(Thread t, long ms) { try { t.join(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    /** the TV's own home, else the fallback home of «إنقاذ تلفزيونك» (R-735: the TV's own was turned off). False: neither is there, or it did not open */
    static boolean openStock(Context c) {
        android.content.ComponentName s = HomeDoor.other(c);
        if (s == null) { android.util.Log.w(TAG, "rescue: the TV has no home of its own that is on"); return false; }
        try { c.startActivity(HomeDoor.intent(s)); android.util.Log.i(TAG, RescueHome.PKG.equals(s.getPackageName()) ? "rescue: the fallback home asked for" : "rescue: the TV's own home asked for"); return true; }
        catch (RuntimeException e) { android.util.Log.w(TAG, "rescue: the TV's own home did not open"); return false; }
    }

    /** the add-on lets the TV's own home be for now, or its watch brings ours back over it at once (R-629, R-669). Not longer than a second: an add-on that hangs holds nothing */
    static void aside(final Context c) {
        join(thread("rescue-aside", new Runnable() { @Override public void run() { sa.urtv.home.ExtrasTrust.call(c, sa.urtv.home.ExtrasWords.WATCH, sa.urtv.home.ExtrasWords.ASIDE, null); } }), 1_000);
    }

    /** the first retry opens the TV's own home once more (the first try may have come before it was ready); never later, over whatever the person watches */
    static void openStockOnce(Context c) { if ("1".equals(SetupHook.trim(new FileStore(c).get(HomeBook.Tries.FILE)))) openStock(c); }

    /** our home's process, when it runs: it may be the one that hangs. Android starts it again when it is needed, and then it passes Home on */
    static void endHome(Context c) {
        int pid = homeProcess(c);
        if (pid != 0) { android.os.Process.killProcess(pid); android.util.Log.i(TAG, "rescue: our home was ended"); }
    }

    /** the number of our home's process; 0: it does not run */
    static int homeProcess(Context c) {
        android.app.ActivityManager am = (android.app.ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        java.util.List<android.app.ActivityManager.RunningAppProcessInfo> all = am == null ? null : am.getRunningAppProcesses();
        if (all != null) for (android.app.ActivityManager.RunningAppProcessInfo p : all)
            if (p.processName.equals(c.getPackageName()) && p.uid == android.os.Process.myUid() && p.pid != android.os.Process.myPid()) return p.pid;
        return 0;
    }

    /** the add-on asks the state again; until it has a yes its filter, watch and catch are off. No answer: go on (it asks by itself at its start) */
    static void tellAddon(final Context c) {
        thread("rescue-addon", new Runnable() { @Override public void run() {
            for (int i = 0; i < 3 && !sa.urtv.home.Extras.trustChanged(c); i++) SystemClock.sleep(2_000);   // it did not hear it: once more; its yes also ends by itself (TrustLease)
        } });
    }
}
