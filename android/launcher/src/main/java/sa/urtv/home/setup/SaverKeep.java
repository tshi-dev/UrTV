package sa.urtv.home.setup;

import android.content.ContentResolver;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.HandlerThread;
import android.provider.Settings;
import android.util.Log;

/**
 * 4.4 (R-475) the screensaver keeper: while the person chose ours (OWNED, set by our own hand-off), a system reset of screensaver_components is
 * put back once (WRITE_SECURE_SETTINGS only), else said once at the home's next start; a choice the person made is theirs (the flag is cleared).
 * Read at boot (SetupBootReceiver), at the home's start (SetupHook) and live (an observer on the two settings, registered once per process).
 * SaverKeepRule decides; the log has fixed words only (tag UrTVSaverKeep). Never on the UI thread; never throws.
 */
public final class SaverKeep {
    private SaverKeep() { }

    static final String OWNED = "saver-owned.txt", TOLD = "saver-keep-told.txt", TAG = "UrTVSaverKeep";
    /** the notice, one short line (docs/ui/SIMPLE.md: at most 8 words) */
    static final String TEXT = sa.urtv.home.S.n("التلفزيون رجّع شاشة التوقف لشاشته، ترجّعها من إعداداته");
    private static final String COMPS = "screensaver_components", DEF = "screensaver_default_component", ENABLED = "screensaver_enabled";

    private static volatile boolean restored, watching;
    private static volatile String lastEnabled;
    private static volatile String pendingText;
    private static volatile Context toldApp;

    static boolean owned(Context app) { return "1".equals(trim(new FileStore(app).get(OWNED))); }

    /** our own hand-off (or dock.sh saver-keep): on = the person chose ours; off forgets it */
    public static void setOwned(Context c, boolean on) {
        try {
            FileStore s = new FileStore(c.getApplicationContext());
            s.put(OWNED, on ? "1" : "");
            if (!on) s.put(TOLD, "");
        } catch (Exception ignored) { }
    }

    /** dock.sh saver-keep status */
    public static String status(Context c) {
        Context app = c.getApplicationContext();
        return "saver-keep: " + (owned(app) ? "on" : "off") + (canWrite(app) ? " (puts ours back)" : " (no WRITE_SECURE_SETTINGS: says so once instead)");
    }

    public static void atBoot(Context c) {
        final Context app = c.getApplicationContext();
        try { new Thread(() -> check(app, false), "saver-keep-boot").start(); } catch (RuntimeException ignored) { }
    }

    /** the home's start (already on SetupHook's thread): the notice a boot left, the observer once, and one read */
    static void atHomeStart(Context app) {
        try {
            String t = trim(new FileStore(app).get(TOLD));
            if (t.startsWith("pending:")) { toldApp = app; pendingText = sa.urtv.home.S.tv(TEXT); }
            watch(app);
            check(app, false);
        } catch (RuntimeException ignored) { }
    }

    private static synchronized void watch(final Context app) {
        if (watching) return;
        HandlerThread t = new HandlerThread("saver-keep");
        t.start();
        ContentObserver o = new ContentObserver(new Handler(t.getLooper())) {
            @Override public void onChange(boolean self) { check(app, true); }
        };
        ContentResolver cr = app.getContentResolver();
        lastEnabled = Settings.Secure.getString(cr, ENABLED);
        cr.registerContentObserver(Settings.Secure.getUriFor(COMPS), false, o);
        cr.registerContentObserver(Settings.Secure.getUriFor(ENABLED), false, o);
        watching = true;
    }

    static synchronized void check(Context app, boolean live) {
        try {
            ContentResolver cr = app.getContentResolver();
            String comps = Settings.Secure.getString(cr, COMPS), def = Settings.Secure.getString(cr, DEF), en = Settings.Secure.getString(cr, ENABLED);
            boolean offLive = live && "0".equals(en) && !"0".equals(lastEnabled);
            lastEnabled = en;
            FileStore store = new FileStore(app);
            String key = String.valueOf(comps);
            String t = trim(store.get(TOLD));
            boolean told = t.equals("pending:" + key) || t.equals("told:" + key);
            boolean busy = SetupRunner.get().running() || SetupRecovery.pending(app);
            int d = SaverKeepRule.decide(owned(app), comps, def, live, offLive, canWrite(app), restored, told, busy);
            if (d == SaverKeepRule.RESTORE) {
                restored = true;   // once per run: a TV that resets it again gets the notice, never a fight
                boolean ok = Settings.Secure.putString(cr, COMPS, SaverKeepRule.OURS);
                Log.i(TAG, ok ? "reset by the TV: ours put back once" : "reset by the TV: the write was refused");
            } else if (d == SaverKeepRule.NUDGE) {
                store.put(TOLD, "pending:" + key);
                toldApp = app;
                pendingText = sa.urtv.home.S.tv(TEXT);
                Log.i(TAG, "reset by the TV: the home says so once");
            } else if (d == SaverKeepRule.RELEASE) {
                setOwned(app, false);
                Log.i(TAG, "the person chose another screensaver or none: not ours to keep any more");
            }
        } catch (Exception e) {
            Log.i(TAG, "not read");
        }
    }

    private static boolean canWrite(Context app) {
        return app.checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED;
    }

    /** the UI thread: the notice to show, or null */
    public static String pending() { return pendingText; }

    /** shown: said once, marked told on a thread of its own */
    public static void shown() {
        pendingText = null;
        final Context app = toldApp;
        if (app == null) return;
        try {
            new Thread(() -> {
                try {
                    FileStore s = new FileStore(app);
                    String t = trim(s.get(TOLD));
                    if (t.startsWith("pending:")) s.put(TOLD, "told:" + t.substring(8));
                } catch (Exception ignored) { }
            }, "saver-keep-told").start();
        } catch (RuntimeException ignored) { }
    }

    private static String trim(String s) { return s == null ? "" : s.trim(); }
}
