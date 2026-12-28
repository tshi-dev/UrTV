package sa.urtv.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;

/**
 * 4.4 «البيت نايم» on this TV: one line kept in a file of its own (AsleepRule), and one question asked of it, {@link #on}. It is one more reason for the quiet that «ساعات الهدوء»
 * made (tilawah.Prefs.quietNow asks it), never a second quiet. Nothing of the person's settings is written, no alarm is set and nothing runs: it is over when its time is.
 */
final class Asleep {
    private Asleep() { }

    static final String PREFS = "asleep", LINE = "line", ADHAN = "adhan", ASKED = "asked";

    private static AsleepRule.State kept;
    private static boolean read;
    private static int boot = -1;   // which start of the TV this is: it cannot change while we live

    private static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    static int boot(Context c) {
        if (boot < 0) try { boot = Math.max(0, Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, 0)); } catch (RuntimeException e) { boot = 0; }
        return boot;
    }

    /** how long the house still sleeps, in ms; 0: it does not */
    static synchronized long left(Context c) {
        if (!read) { kept = AsleepRule.parse(prefs(c).getString(LINE, "")); read = true; }
        if (kept == null) return 0;
        long l = AsleepRule.left(kept, System.currentTimeMillis(), SystemClock.elapsedRealtime(), boot(c));
        if (l <= 0) { kept = null; prefs(c).edit().remove(LINE).apply(); }   // over is over: a clock that is wrong after the next power cut does not bring it back
        return l;
    }

    static boolean on(Context c) { return left(c) > 0; }

    /** it was asked for until Fajr */
    static synchronized boolean toFajr(Context c) { return left(c) > 0 && kept != null && kept.fajr; }

    /** …for the veil: a light start (LightStart) draws nothing of ours over the home */
    static long dark(Context c) { return LightStart.on() ? 0 : left(c); }

    /** the moment it ends, on the clock of now */
    static long until(Context c) { return System.currentTimeMillis() + left(c); }

    /** on for this long, or off (0). What we were playing by ourselves stops; what somebody starts after this is theirs */
    static void set(Context c, long length, boolean toFajr) {
        synchronized (Asleep.class) {
            kept = length <= 0 ? null : AsleepRule.start(System.currentTimeMillis(), SystemClock.elapsedRealtime(), boot(c), length, toFajr);
            read = true;
            SharedPreferences.Editor e = prefs(c).edit();
            if (kept == null) e.remove(LINE); else e.putString(LINE, AsleepRule.line(kept));
            e.apply();
        }
        if (length > 0) sa.urtv.home.tilawah.AsleepAdhan.hush(c);
        AsleepVeil.changed();
        Ads.playbackChanged(c);   // the games ask again whether they may sound (NowPlayingProvider «ads»)
        tell(c);
    }

    // ---- the adhan, asked once

    static int adhanMode(Context c) { return AsleepRule.mode(prefs(c).getString(ADHAN, "")); }
    static boolean asked(Context c) { return prefs(c).getBoolean(ASKED, false); }
    /** the question was seen (Back is an answer too: as it is) */
    static void asked(Context c, int mode) { prefs(c).edit().putBoolean(ASKED, true).putString(ADHAN, AsleepRule.WORDS[mode]).apply(); }

    // ---- the screensaver app has a copy (its AsleepMask): the end, on the clock both apps share (the time since the TV started)

    /** 0: it is off */
    static long untilUp(Context c) { long l = left(c); return l <= 0 ? 0 : SystemClock.elapsedRealtime() + l; }

    private static void tell(Context c) {
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            synchronized (AsleepRule.class) {   // one after the other, each with what stands now
                Bundle b = new Bundle();
                b.putLong("until", untilUp(app));
                try { Bundle told = !HomePage.providerIsOurs(app) ? null : app.getContentResolver().call(Uri.parse("content://sa.urtv.screensaver.config"), "asleep_mask", null, b); }
                catch (RuntimeException ignored) { }   // not installed, or older: it asks by itself
            }
        }, "asleep-tell").start();
    }
}
