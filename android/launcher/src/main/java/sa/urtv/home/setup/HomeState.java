package sa.urtv.home.setup;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;

/**
 * 4.4 (HomeTrust on the TV): read anywhere from its small file; written only by asking {@link HomeStateProvider}, which lives in the rescue's own process, so the add-on
 * gets an answer, and the rescue its file, also while our home hangs.
 */
public final class HomeState {
    private HomeState() { }

    static final String AUTHORITY = sa.urtv.home.ExtrasWords.TRUST_AUTHORITY;
    /** the provider's words: TRUST is the add-on's question; the others are this app's own */
    static final String TRUST = sa.urtv.home.ExtrasWords.TRUST, SETTLE = "settle", ARM = "arm", FIELD = "field", PASS = "pass", FAIL = "fail", CLEAR = "clear";
    static final String TAKE = sa.urtv.home.ExtrasWords.TAKE, FILTER = sa.urtv.home.ExtrasWords.FILTER, RESULT = "result", UNTIL = "until", KEY = "key", VALUE = "value";

    /** Android's own number of this start of the TV; -1 when it does not say (before Android 7) */
    static long boot(Context c) {
        try { return Settings.Global.getInt(c.getContentResolver(), "boot_count", -1); } catch (RuntimeException e) { return -1; }
    }

    /** the state as it counts now: a trial that nobody finished reads as FAILED */
    static HomeTrust read(Context c) {
        FileStore f = new FileStore(c);
        String t = f.get(HomeTrust.FILE);
        boolean known = t != null || f.get(HomeTrust.KNOWN) != null;
        return HomeTrust.read(t, known, known ? null : first(c, f)).at(boot(c), SystemClock.elapsedRealtime());
    }

    /** the first look on this TV (HomeTrust.first), before any file is there */
    static HomeTrust first(Context c, FileStore f) {
        boolean updated = false;
        try {
            android.content.pm.PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            updated = p.lastUpdateTime > p.firstInstallTime;
        } catch (Exception ignored) { }
        boolean ours = SetupHook.oursIsDefault(c) || sa.urtv.home.ExtrasWords.ROLE_OURS.equals(sa.urtv.home.Extras.homeRole(c));
        return HomeTrust.first(updated, ours, SetupHook.journalState(f), "1".equals(SetupHook.trim(f.get(SetupEngine.HOME_WANTED))));
    }

    /** our home may take Home and keep it (never throws; not readable = no) */
    public static boolean mayTake(Context c) { try { return read(c).mayTake(); } catch (RuntimeException e) { return false; } }

    /** the line of the problem report (HomeTrust.reportLine), also after a rescue with no adb */
    public static String reportLine(Context c) {
        try { FileStore f = new FileStore(c); return HomeTrust.reportLine(read(c), f.get(ShortStarts.FILE), f.get(Rescue.OWED)); } catch (RuntimeException e) { return "- Home trial: not readable"; }
    }

    /** the first look is written down, once; blocks (never on the UI thread) */
    static void settle(Context c) {
        FileStore f = new FileStore(c);
        if (f.get(HomeTrust.FILE) == null && f.get(HomeTrust.KNOWN) == null) call(c, SETTLE, null, null);
    }

    static void settleSoon(final Context c) {
        final Context app = c.getApplicationContext();
        new Thread(new Runnable() { @Override public void run() { try { settle(app); } catch (RuntimeException ignored) { } } }, "home-state").start();
    }

    /** a trial begins, or goes on to its next stage: the rescue comes when {@code ms} pass without another word. False: not written, so nothing may be switched */
    static boolean arm(Context c, long ms) {
        Bundle b = new Bundle();
        b.putLong(UNTIL, SystemClock.elapsedRealtime() + ms);
        return ok(call(c, ARM, null, b));
    }

    /** one more word in the state's record (watch, step, ready) */
    static boolean field(Context c, String key, String value) {
        Bundle b = new Bundle();
        b.putString(KEY, key); b.putString(VALUE, value);
        return ok(call(c, FIELD, null, b));
    }

    static boolean pass(Context c) { return ok(call(c, PASS, null, null)); }

    /** the rescue: FAILED is written, the add-on told, the TV's own home opened and given Home back (Rescue). Never waits for the whole of it */
    public static boolean fail(Context c, String why) { return ok(call(c, FAIL, why, null)); }

    /** «تراجع», or the person took the TV's own home themselves: nothing is tried any more (a failed trial stays failed) */
    static void clear(Context c) { call(c, CLEAR, null, null); }

    private static boolean ok(Bundle b) { return b != null && b.getBoolean(RESULT, false); }

    private static Bundle call(Context c, String method, String arg, Bundle extras) {
        try { return c.getContentResolver().call(Uri.parse("content://" + AUTHORITY), method, arg, extras); }
        catch (RuntimeException e) { android.util.Log.w("UrTVRescue", "home state: no answer"); return null; }
    }

    // ---- ShortStarts: starts of the TV that ended at once

    /** at the start of the home's process: ten minutes after the TV's start this start is a good one, key or no key */
    public static void startIsFineLater(final Context c) {
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() { @Override public void run() { startIsFine(c); } }, Math.max(0, ShortStarts.LONG_ENOUGH_MS - SystemClock.elapsedRealtime()));
    }

    private static volatile long okWritten = -2;

    /** a key came to one of our screens, or the TV is on long enough: this start is a good one. Cheap after the first time; written on a thread */
    public static void startIsFine(final Context c) {
        final Context app = c.getApplicationContext();
        if (okWritten != -2) return;
        okWritten = -1;
        new Thread(new Runnable() {
            @Override public void run() {
                try { long b = boot(app); boolean was = held(app); new FileStore(app).put(ShortStarts.OK_FILE, b + "\n"); okWritten = b; if (was) SetupHook.tellWatchNow(app); }
                catch (Exception e) { okWritten = -2; }
            }
        }, "home-starts").start();
    }

    /** this start is counted (once per start of the TV, whoever asks first); true: our home, its watch, catch and filter are held back now */
    static boolean held(Context c) {
        try {
            FileStore f = new FileStore(c);
            long boot = boot(c), ok = okBoot(f);
            ShortStarts last = ShortStarts.parse(f.get(ShortStarts.FILE)), now = ShortStarts.at(last, ok, boot);
            if (now != last) f.put(ShortStarts.FILE, now.text());
            return now.held(ok) && SystemClock.elapsedRealtime() < ShortStarts.LONG_ENOUGH_MS;
        } catch (Exception e) {
            return false;
        }
    }

    private static long okBoot(FileStore f) { try { return Long.parseLong(SetupHook.trim(f.get(ShortStarts.OK_FILE))); } catch (NumberFormatException e) { return -1; } }
}
