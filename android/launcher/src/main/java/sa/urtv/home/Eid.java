package sa.urtv.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;

/**
 * 4.5 «العيد»: what is kept of it on this TV, in a file of its own: the switch, the Eid that was turned off, the answer to «العيد بكرة؟» (a day, good for that Eid only: EidRule.house) and
 * when the greeting was last put aside. The home owns it, as it owns «وضع الضيوف»; the screensaver has a copy (its EidMask), for its page. The person's Hijri correction is never written.
 */
final class Eid {
    private Eid() { }

    static final String PREFS = "eid", ON = "on", OFF = "off", SAID = "said", PART = "part", AT = "at", ASKED = "asked", ASKED_AT = "asked_at", ASKED_DAY = "asked_day";

    private static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    static boolean on(Context c) { return prefs(c).getBoolean(ON, true); }
    static String off(Context c) { return prefs(c).getString(OFF, ""); }
    static long said(Context c) { return prefs(c).getLong(SAID, 0); }

    /** for any card of the home: the Hijri {year, month, day} of an epoch day as this house keeps it (EidRule.house); {@code fragment} is the settings' own (ConfigSnapshot.fragment) */
    static int[] house(Context c, String fragment, long day) { return EidRule.house(day, HijriShift.fromFragment(fragment), said(c)); }

    /** the switch of the settings; on again brings back an Eid that was turned off too */
    static void set(Context c, boolean yes) { prefs(c).edit().putBoolean(ON, yes).putString(OFF, "").putString(PART, "").apply(); tell(c); }

    /** one press on the greeting: nothing more of this Eid, on the home and the screensaver */
    static void stop(Context c, EidRule.Now n) { prefs(c).edit().putString(OFF, n.key()).apply(); tell(c); }

    /** the day they said is the Eid; 0: as the calendar has it */
    static void say(Context c, long day) { prefs(c).edit().putLong(SAID, day).putString(PART, "").apply(); tell(c); }

    static EidRule.Now now(Context c, long day, int minute, int maghrib, int isha, int shift) { return EidRule.now(on(c), off(c), day, minute, maghrib, isha, shift, said(c)); }

    static boolean greets(Context c, EidRule.Now n) { SharedPreferences p = prefs(c); return EidRule.greets(n.part(), p.getString(PART, ""), p.getLong(AT, 0), System.currentTimeMillis()); }
    static void aside(Context c, EidRule.Now n) { prefs(c).edit().putString(PART, n.part()).putLong(AT, System.currentTimeMillis()).apply(); }

    static boolean asks(Context c, long day) { SharedPreferences p = prefs(c); return EidRule.asks(p.getLong(ASKED_DAY, 0) == day ? p.getInt(ASKED, 0) : 0, p.getLong(ASKED_AT, 0), System.currentTimeMillis()); }
    static void asked(Context c, long day) {
        SharedPreferences p = prefs(c);
        p.edit().putInt(ASKED, p.getLong(ASKED_DAY, 0) == day ? p.getInt(ASKED, 0) + 1 : 1).putLong(ASKED_DAY, day).putLong(ASKED_AT, System.currentTimeMillis()).apply();
    }

    static void listen(Context c, SharedPreferences.OnSharedPreferenceChangeListener l, boolean yes) {
        if (yes) prefs(c).registerOnSharedPreferenceChangeListener(l); else prefs(c).unregisterOnSharedPreferenceChangeListener(l);
    }

    /** the screensaver's copy, told on a thread; each telling says what stands when its turn comes */
    private static void tell(Context c) {
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            synchronized (Eid.class) {
                Bundle b = new Bundle();
                b.putString("eid", EidNow.words(app));
                try { app.getContentResolver().call(Uri.parse("content://sa.urtv.screensaver.config"), "eid_mask", null, b); } catch (RuntimeException ignored) { }   // not installed, or older: it asks by itself
            }
        }, "eid-tell").start();
    }
}
