package sa.urtv.home;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/** CrashLoop's file in the app's own files (written at once: the process may be dying), and the process's hook. Never throws. */
public final class CrashLoopStore {
    private CrashLoopStore() { }

    static CrashLoop read(Context c) {
        try {
            File f = new File(c.getFilesDir(), CrashLoop.FILE);
            if (!f.isFile()) return CrashLoop.parse(null);
            return CrashLoop.parse(new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
        } catch (Exception e) {
            return CrashLoop.parse(null);
        }
    }

    /** the in-memory state: held for the few microseconds a step takes, never across the disk (4.3.5 review F7) */
    private static final Object LOCK = new Object();
    /** the file: held by the background writer and the dying process's handler while they write and fsync */
    private static final Object FILE_LOCK = new Object();
    /** 4.4 review F7 (R1): opened() and drew() are written here, never with an fsync on the UI thread; the crash handler and the hook still write at once */
    private static final java.util.concurrent.ExecutorService BG = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "crashloop-store");
        t.setDaemon(true);
        return t;
    });

    /**
     * 4.3.5 review F4 (R1): the process's state, kept here and changed at once (no disk); the file is written behind it on BG. Only the crash
     * handler writes on the spot (the process is dying). The hook still reads the small file once, at the process's start.
     */
    private static volatile CrashLoop state;

    private static void save(final Context c, final CrashLoop s) {
        final Context app = c.getApplicationContext() != null ? c.getApplicationContext() : c;
        try {
            BG.execute(() -> {
                synchronized (FILE_LOCK) {   // the disk under its own lock: a UI step (LOCK only) never waits on this fsync
                    synchronized (LOCK) { if (state != s) return; }   // checked with the file held: a newer state (a crash) is never overwritten by this one
                    write(app, s);
                }
            });
        } catch (RuntimeException ignored) {
        }
    }

    private static void step(Context c, java.util.function.UnaryOperator<CrashLoop> f) {
        CrashLoop s;
        synchronized (LOCK) { s = f.apply(state != null ? state : read(c)); state = s; }
        save(c, s);
    }

    /** R-713: over the file's own bytes, always as many: a TV with a full storage has no room for a new one, and that is when the home dies (it was emptied first and stayed empty) */
    static void write(Context c, CrashLoop s) {
        byte[] b = java.util.Arrays.copyOf(s.text().getBytes(StandardCharsets.UTF_8), SIZE);
        for (int i = b.length - 1; i >= 0 && b[i] == 0; i--) b[i] = '\n';
        try (java.io.RandomAccessFile o = new java.io.RandomAccessFile(new File(c.getFilesDir(), CrashLoop.FILE), "rw")) {
            o.write(b);
            if (o.length() != SIZE) o.setLength(SIZE);
            o.getFD().sync();
        } catch (Exception ignored) {
        }
    }

    private static final int SIZE = 512;

    /** R-713: the clock of the counts (CrashLoop.baseFor): it does not jump when the network sets the TV's own */
    private static volatile long base;

    static long now() { long b = base; return b == 0 ? System.currentTimeMillis() : b + android.os.SystemClock.elapsedRealtime(); }

    /** HomeApp.onCreate, first: this start is counted (in memory at once, on disk behind it), and a crash of this process is written before the old handler takes it down */
    static void hook(final Context app) {
        final long boot = sa.urtv.home.setup.HomeState.boot(app), wall = System.currentTimeMillis(), on = android.os.SystemClock.elapsedRealtime();
        step(app, s -> { base = s.baseFor(boot, wall, on); return s.started(base + on, BuildConfig.VERSION_CODE, boot).on(base); });   // a new version starts with nothing counted (review F5)
        LightStart.set(state.light(now()));
        if (state.prevCounted) sa.urtv.home.setup.SetupHook.lostByCrash(app);   // R-737: Android 8 and 9 may have taken Home for it (a crash outside Java)
        if (LightStart.on()) android.util.Log.i("UrTVCrash", "a light start after a repair");
        if (android.os.Build.VERSION.SDK_INT >= 30) {   // 4.4 beta 3: how the last process ended, asked of Android off the UI thread (an older TV cannot say: nothing counted)
            try { EXITS.execute(() -> exits(app)); } catch (RuntimeException ignored) { }
        }
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                if (Front.homeFalls()) crash(app);   // a game or a settings page that failed goes back to the home: that one is well
            } catch (Throwable ignored) { }
            // R-718: Android takes the place of the TV's home away from an app of ours that «crashed» (AppErrors: its preferred home is cleared, and on some versions its role): Home then opened a question or the
            // TV's own home, and nothing of ours ran to repair it. A process that just ends keeps it, and Android opens the home again. The trace is in the log already (Android 8's own first handler)
            try { sign(app); } catch (Throwable ignored) { }
            try { android.os.Process.killProcess(android.os.Process.myPid()); } catch (Throwable ignored) { }
            if (prev != null) prev.uncaughtException(t, e);
        });
    }

    /** the process ends by a crash, or by StuckWatch before any page: counted and written now, on the caller's thread */
    static void crash(Context app) {
        CrashLoop s;
        synchronized (LOCK) { s = (state != null ? state : read(app)).crashed(now(), asked && !passed); state = s; }
        synchronized (FILE_LOCK) { write(app, s); }
        if (bareStart && !asked) page(app, true);   // R-713: it died before any screen even without its extras: there is nothing left to leave out
    }

    /** this start left the extras out (HomeApp) */
    static volatile boolean bareStart;

    /** the rescue's page now, before this process ends, as after a press of Home (R-759: on a TV whose own home was chosen, that one comes and not ours): {@code tried}: ours was repaired already, so the TV's own home comes. Only while Android has us in front: a broadcast that woke us shows nobody anything */
    static void page(Context app, boolean tried) {
        try {
            android.app.ActivityManager.RunningAppProcessInfo me = new android.app.ActivityManager.RunningAppProcessInfo();
            android.app.ActivityManager.getMyMemoryState(me);
            if (me.importance != FOREGROUND || !NetGateAndroid.displayOn(app)) return;
            app.startActivity(new android.content.Intent(app, SafeActivity.class).putExtra(SafeActivity.TRIED, tried).putExtra(SafeActivity.HOME, true).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable ignored) { }
    }

    private static volatile int told = -1;

    /** R-718: the process is about to end itself because it failed: Android 11 and newer keep that with its end (failed), and a page that is not the home is closed, or Android would open it again */
    static void sign(Context app) {
        if (android.os.Build.VERSION.SDK_INT >= 30) { try { ((android.app.ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE)).setProcessStateSummary(new byte[] {FAILED}); } catch (RuntimeException ignored) { } }
        Front.closeOther();
    }

    private static final byte FAILED = 2;

    /** R-718: an end of the home's process that it signed itself; for Android it is a plain kill */
    @android.annotation.TargetApi(30)
    public static boolean signed(android.app.ApplicationExitInfo e) { byte[] s = e.getProcessStateSummary(); return s != null && s.length == 1 && s[0] == FAILED; }

    /** which page is in front, kept by Android with the process (Android 11 and newer): an end of it for memory while a game was in front is not the home's (exits) */
    static void front(Context c, final boolean home) {
        if (android.os.Build.VERSION.SDK_INT < 30 || told == (home ? 1 : 0)) return;
        told = home ? 1 : 0;
        final Context app = c.getApplicationContext();
        try { EXITS.execute(() -> { try { ((android.app.ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE)).setProcessStateSummary(new byte[] {(byte) (home ? 1 : 0)}); } catch (RuntimeException ignored) { } }); } catch (RuntimeException ignored) { }
    }

    private static final java.util.concurrent.ExecutorService EXITS = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "crash-exits");
        t.setDaemon(true);
        return t;
    });

    /** the importance of a home screen in front (ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND), and of what the person still sees (PERCEPTIBLE) */
    static final int FOREGROUND = 100, PERCEPTIBLE = 230;

    /**
     * 4.4 beta 3: the home's own process ended by a low-memory kill (ApplicationExitInfo.REASON_LOW_MEMORY) since the last one judged: in front, judged by
     * CrashLoop.lowMemoryKill (it counts toward safe mode like a quick crash); in front or perceptible, a sign of a weak TV for «الوضع الخفيف» (LiteAuto.OOM).
     * The last kill judged is kept, so each counts once. Android 11+ only.
     */
    @android.annotation.TargetApi(30)
    private static void exits(Context app) {
        try {
            android.app.ActivityManager am = (android.app.ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE);
            android.content.SharedPreferences sp = app.getSharedPreferences("crashloop", Context.MODE_PRIVATE);
            long seen = sp.getLong("oom_seen", 0), latest = seen;
            if (android.os.Build.VERSION.SDK_INT < 30) return;   // (the hook checks it too; ApplicationExitInfo is Android 11's)
            boolean first = true;
            for (android.app.ApplicationExitInfo e : am.getHistoricalProcessExitReasons(app.getPackageName(), 0, 8)) {
                long[] k = kill(e);   // {at, importance, why} of an end of the home's process that says it failed; null for any other end
                if (e.getTimestamp() > latest) latest = e.getTimestamp();
                if (!"sa.urtv.home".equals(e.getProcessName()) || e.getTimestamp() <= seen) continue;
                if (first && k == null && fine(e.getReason())) step(app, CrashLoop::lastEndWasFine);   // R-713: the last one (they come newest first) was closed, not broken
                first = false;
                if (k == null) continue;
                final long now = now(), at = now - Math.max(0, System.currentTimeMillis() - k[0]);
                final byte[] page = android.os.Build.VERSION.SDK_INT >= 30 ? e.getProcessStateSummary() : null;   // front(): null where it was never told
                final boolean front = k[1] <= FOREGROUND && (page == null || page.length != 1 || page[0] != 0);
                android.util.Log.i("UrTVCrash", (k[2] == android.app.ApplicationExitInfo.REASON_LOW_MEMORY ? "low-memory kill" : "ended, reason " + k[2]) + ", importance " + k[1]);
                step(app, s -> s.lowMemoryKill(at, front, now));
                if (k[2] == android.app.ApplicationExitInfo.REASON_LOW_MEMORY && k[1] <= PERCEPTIBLE) LiteAutoStore.noteAt(app, LiteAuto.OOM, k[0]);   // at the kill's own time (old ones fall out of LiteAuto's 14 days)
            }
            if (latest != seen) sp.edit().putLong("oom_seen", latest).commit();
        } catch (RuntimeException ignored) { }
    }

    /** R-713: the person closed the app, a permission was changed, an app was updated: nothing of ours failed */
    private static boolean fine(int reason) {
        if (android.os.Build.VERSION.SDK_INT < 30) return false;
        return reason == android.app.ApplicationExitInfo.REASON_USER_REQUESTED || reason == android.app.ApplicationExitInfo.REASON_USER_STOPPED || reason == android.app.ApplicationExitInfo.REASON_PERMISSION_CHANGE
            || reason == 15 || reason == 16;   // PACKAGE_STATE_CHANGE, PACKAGE_UPDATED (Android 14's)
    }

    /** {at, importance, why} when Android says the home's own process was ended for memory, crashed outside Java or did not answer (R-713), else null. A crash in Java wrote itself down */
    @android.annotation.TargetApi(30)
    private static long[] kill(Object o) {   // (an Object: the class is named only after the version check, for an Android 8 TV)
        if (android.os.Build.VERSION.SDK_INT < 30 || !(o instanceof android.app.ApplicationExitInfo)) return null;
        android.app.ApplicationExitInfo e = (android.app.ApplicationExitInfo) o;
        int why = e.getReason();
        boolean failed = why == android.app.ApplicationExitInfo.REASON_LOW_MEMORY || why == android.app.ApplicationExitInfo.REASON_CRASH_NATIVE || why == android.app.ApplicationExitInfo.REASON_ANR
            || why == android.app.ApplicationExitInfo.REASON_INITIALIZATION_FAILURE || why == android.app.ApplicationExitInfo.REASON_SIGNALED && e.getStatus() != 9;
        if (!failed || !"sa.urtv.home".equals(e.getProcessName())) return null;
        return new long[] {e.getTimestamp(), e.getImportance(), why};
    }

    /** MainActivity.onCreate: the state in memory (the hook's), never the disk */
    static boolean safe(Context c) { CrashLoop s = state; return (s != null ? s : read(c)).safe(now()); }

    /** R-713: the process died again and again before any screen opened: this start leaves out what is not the home itself (HomeApp) */
    static boolean bare(Context c) { CrashLoop s = state; return (s != null ? s : read(c)).bare(now()); }

    /** the home screen opened (MainActivity.onCreate, not in safe mode): it must draw within CrashLoop.FRAME_MS */
    static void opened(Context c) {
        drewMarked = false;   // a second home screen in this process (the activity made again) is judged on its own first frame (4.4 review F8)
        passed = false;
        final long now = now();
        step(c, s -> s.opened(now));
    }

    private static volatile boolean drewMarked;

    /** the home screen drew its first frame (once per process) */
    static void drew(Context c) {
        if (drewMarked) return;
        drewMarked = true;
        final long now = now();
        CrashLoop was = state;   // 4.4 beta 3 (LiteAuto): a first frame slower than SLOW_MS is a sign of a weak TV
        if (was != null && was.openedAt > 0 && now - was.openedAt > LiteAuto.SLOW_MS) LiteAutoStore.note(c, LiteAuto.SLOW);
        step(c, s -> s.drewFrame(now));
        final Context app = c.getApplicationContext();
        sa.urtv.home.setup.SetupHook.homeDrew(app);
        if (!living) { living = true; new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> lived(app), CrashLoop.QUICK_MS); }
    }

    static boolean hasDrawn() { return drewMarked; }

    /** the home screen was asked for in this process: from the first line of MainActivity.onCreate */
    static volatile boolean asked;

    /** R-762: and it only passed the press on (HomeDoor: ours rests, or may not be the home): nothing of the home was made, so a death here is not the home's, nor the failed try after a repair */
    static volatile boolean passed;

    static boolean suspect() { CrashLoop s = state; return s != null && s.suspect(now()); }

    private static boolean living;
    private static volatile boolean livedNow;

    /** R-713: a minute after its first picture this home is still here: a good start. What a repair had put aside comes back (HomeState.lives) */
    private static void lived(Context app) {
        livedNow = true;
        step(app, CrashLoop::lived);
        sa.urtv.home.setup.HomeState.lives(app);
        sa.urtv.home.setup.SetupHook.homeLived(app);   // R-735: this start of the TV is a good one
    }

    /** R-713: the home screen left the front (or came back): only in the first minute, when it matters whether an end came with it in front */
    static void left(Context c, boolean gone) {
        CrashLoop s = state;
        if (!livedNow && s != null && s.left != gone) step(c, x -> x.left(gone));
    }

    /** R-714: the page in front stopped answering {@code ago} ms ago, or never drew, and the process is being ended (StuckWatch): written at once, on the caller's thread. Another page than the home counts nothing */
    static void stuck(Context app, long ago, boolean home) {
        CrashLoop s;
        final long now = now();
        synchronized (LOCK) { s = state != null ? state : read(app); if (home) s = s.stuck(now - ago, now, !drewMarked); state = s; }
        synchronized (FILE_LOCK) { write(app, s); }
    }

    /** R-716: the rescue's process: the try after the repair is written down as failed */
    static boolean failed(Context c) {
        CrashLoop s = read(c);
        return s.safe(clock(c, s));
    }

    private static long clock(Context c, CrashLoop s) {
        long on = android.os.SystemClock.elapsedRealtime();
        return s.baseFor(sa.urtv.home.setup.HomeState.boot(c), System.currentTimeMillis(), on) + on;
    }

    /**
     * R-715: the rescue's process: nothing counted, the next start is the one try after the repair, light for {@code lightMs}. R-762: a home that came back meanwhile (Android starts it for the
     * add-on's question, or its page again) has the old count in its memory: it would show the page of the failed home when our icon opens it. It is ended, and what it may have written is written over
     */
    static void again(Context c, long lightMs) {
        synchronized (FILE_LOCK) {
            CrashLoop s = read(c), fresh = s.again(clock(c, s) + lightMs);
            write(c, fresh);
            sa.urtv.home.setup.HomeCare.end(c);
            write(c, fresh);
        }
    }

    /** R-715: the light time is over and this home lived: the full one is drawn at this return (MainActivity) */
    static boolean lightOver() { CrashLoop s = state; return LightStart.on() && livedNow && s != null && !s.light(now()); }

    /** the last failed starts are forgotten */
    static void clear(Context c) { step(c, CrashLoop::cleared); }
}
