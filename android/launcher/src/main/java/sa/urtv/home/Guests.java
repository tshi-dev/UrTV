package sa.urtv.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;

/**
 * «وضع الضيوف»: one press and the home is the guests' (GuestsScreen), with nothing of the family on it. It is a MASK over the home and the screensaver, as «الوضع البسيط» is: only
 * this switch is kept (a file of its own), and ConfigSnapshot and the screensaver's address go through GuestsRule while it is on. Not one of the person's settings is written, so
 * «الضيوف راحوا» is the home as it was, after a restart too. What a guest may see is decided in GuestsRule, nowhere else.
 */
final class Guests {
    private Guests() { }

    static final String PREFS = "guests", ON = "on", SINCE = "since", ASKED = "asked", PHOTOS = "photos";

    private static volatile Boolean on;   // the file read once for the process: known() is asked at every key and every tick

    private static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    static boolean on(Context c) {
        Boolean b = on;
        if (b == null) on = b = prefs(c).getBoolean(ON, false);
        return b;
    }

    /** as this process last knew it, without a Context (ConfigSnapshot.known: by then the file was read) */
    static boolean known() { Boolean b = on; return b != null && b; }

    static void set(Context c, boolean yes) {
        on = yes;
        prefs(c).edit().putBoolean(ON, yes).putLong(SINCE, yes ? System.currentTimeMillis() : 0).putBoolean(ASKED, false).apply();
        Parental.SESSION.clear();   // what was opened with the PIN before is asked for again
        PhoneApps.invalidate();   // the phone's page says it at once
        tell(c);
    }

    /** «الضيوف راحوا؟» is due now (GuestsRule.asks): once for a mode forgotten until the morning */
    static boolean asksNow(Context c, java.util.TimeZone tz) {
        SharedPreferences p = prefs(c);
        return GuestsRule.asks(on(c), p.getLong(SINCE, 0), p.getBoolean(ASKED, false), System.currentTimeMillis(), tz);
    }

    /** 4.4 «اعرضها على التلفزيون»: may a guest show photos from their own phone (ShowActivity)? Off until the family says yes; it stays as chosen for the next guests */
    static boolean photos(Context c) { return prefs(c).getBoolean(PHOTOS, false); }

    static void photos(Context c, boolean yes) { prefs(c).edit().putBoolean(PHOTOS, yes).apply(); }

    static void asked(Context c) { prefs(c).edit().putBoolean(ASKED, true).apply(); }

    /** the home hears the switch at once, whoever pressed it (the listeners are held weakly: the home keeps {@code l} itself) */
    static void listen(Context c, SharedPreferences.OnSharedPreferenceChangeListener l, boolean yes) {
        if (yes) prefs(c).registerOnSharedPreferenceChangeListener(l); else prefs(c).unregisterOnSharedPreferenceChangeListener(l);
    }

    /** the settings app's copy (its GuestsMask), told on a thread: each telling says what stands when its turn comes, so the last one is right */
    static void tell(Context c) {
        final Context app = c.getApplicationContext();
        final int mine;
        synchronized (WAIT) { mine = ++asked; }
        new Thread(() -> {
            synchronized (Guests.class) {
                Bundle b = new Bundle();
                b.putInt("mask", on(app) ? 1 : 0);
                try { Bundle told = !HomePage.providerIsOurs(app) ? null : app.getContentResolver().call(Uri.parse("content://sa.urtv.screensaver.config"), "guests_mask", null, b); } catch (RuntimeException ignored) { }   // not installed, or older: it asks by itself
            }
            synchronized (WAIT) { said = Math.max(said, mine); }
            MAIN.post(Guests::go);
        }, "guests-tell").start();
    }

    private static final android.os.Handler MAIN = new android.os.Handler(android.os.Looper.getMainLooper());
    private static final Object WAIT = new Object();
    private static int asked, said;
    private static Runnable next;   // the UI thread only

    /** the screensaver, once its app knows of the switch pressed a moment ago (its first page would still show the family's things, R-1240); never later than two seconds */
    static void whenTold(Runnable start) {
        next = start;
        go();
        if (next != null) MAIN.postDelayed(() -> { if (next == start) { next = null; start.run(); } }, 2000);
    }
    /** nothing is on its way to the screensaver: it knows of the last press (R-1694) */
    static boolean told() { synchronized (WAIT) { return said >= asked; } }
    private static void go() {
        synchronized (WAIT) { if (said < asked) return; }
        Runnable r = next; next = null;
        if (r != null) r.run();
    }
}
