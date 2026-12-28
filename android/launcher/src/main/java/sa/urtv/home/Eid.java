package sa.urtv.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;

import java.time.LocalDate;
import java.util.Calendar;

/**
 * 4.5 «العيد»: what is kept of it on this TV, in a file of its own: the switch, the Eid that was turned off, the answer to «العيد بكرة؟» (a day, good for that Eid only: EidRule.house) and
 * when the greeting was last put aside. The home owns it, as it owns «وضع الضيوف»; the screensaver has a copy (its EidMask), for its page. The person's Hijri correction is never written.
 */
public final class Eid {
    private Eid() { }

    static final String PREFS = "eid", ON = "on", OFF = "off", SAID = "said", PART = "part", AT = "at", ASKED = "asked", ASKED_AT = "asked_at", ASKED_DAY = "asked_day";

    /** «تكبير العيد» keeps its switch here too (Takbeer) */
    static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    /** off until the person turns it on in its page (the owner: no new thing by itself) */
    static boolean on(Context c) { return prefs(c).getBoolean(ON, false); }
    static String off(Context c) { return prefs(c).getString(OFF, ""); }
    static long said(Context c) { return prefs(c).getLong(SAID, 0); }

    /** for any card of the home: the Hijri {year, month, day} of an epoch day as this house keeps it (EidRule.house); {@code fragment} is the settings' own (ConfigSnapshot.fragment) */
    public static int[] house(Context c, String fragment, long day) { return EidRule.house(day, HijriShift.fromFragment(fragment), said(c)); }

    /** the epoch day of a calendar's own date (its zone is the city's) */
    public static long dayOf(Calendar c) { return LocalDate.of(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)).toEpochDay(); }

    /** for a line that writes the date of {@code at} out: null when it is the calendar's own, else what their answer made of it (EidRule.moved) */
    public static int[] moved(Context c, String fragment, Calendar at) {
        long said = said(c);
        return said == 0 ? null : EidRule.moved(dayOf(at), HijriShift.fromFragment(fragment), said);
    }

    /** the switch of the settings; on again brings back an Eid that was turned off too */
    static void set(Context c, boolean yes) { prefs(c).edit().putBoolean(ON, yes).putString(OFF, "").putString(PART, "").apply(); tell(c); }

    /** one press on the greeting: nothing more of this Eid, on the home and the screensaver */
    static void stop(Context c, EidRule.Now n) { prefs(c).edit().putString(OFF, n.key()).apply(); tell(c); }

    /** the day they said is the Eid; 0: as the calendar has it */
    static void say(Context c, long day) { prefs(c).edit().putLong(SAID, day).putString(PART, "").apply(); tell(c); days(c); }

    /** the duas that go by a Hijri day are set again with the new one; off the UI thread (their alarms read files) */
    private static void days(Context c) {
        final Context app = c.getApplicationContext();
        new Thread(() -> { try { sa.urtv.home.tilawah.AdhanSync.duas(app); } catch (RuntimeException ignored) { } }, "eid-days").start();
    }

    static EidRule.Now now(Context c, long day, int minute, int maghrib, int isha, int shift) { return EidRule.now(on(c), off(c), day, minute, maghrib, isha, shift, said(c)); }

    /** this evening is the eve of the Fitr for sure: thirty days are full, or they said so. Whether the greeting is on or not */
    static boolean sure(Context c, String fragment, long day) { EidRule.Now n = EidRule.now(true, "", day, 1439, 0, 0, HijriShift.fromFragment(fragment), said(c)); return n.what == EidRule.EVE && n.eid == EidRule.FITR; }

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
    static void tell(Context c) {
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            synchronized (Eid.class) {
                Bundle b = new Bundle();
                b.putString("eid", EidNow.words(app));
                try { Bundle told = !HomePage.providerIsOurs(app) ? null : app.getContentResolver().call(Uri.parse("content://sa.urtv.screensaver.config"), "eid_mask", null, b); } catch (RuntimeException ignored) { }   // not installed, or older: it asks by itself
            }
        }, "eid-tell").start();
    }
}
