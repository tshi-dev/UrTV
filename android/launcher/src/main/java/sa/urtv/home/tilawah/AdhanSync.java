package sa.urtv.home.tilawah;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * The adhan alarm was set for the prayer times as they were. When «تعديل وقت الصلاة», the city, its zone or the calculation method
 * changes (on the TV's screen or from the shell) the alarm has to be set again, or it rings at the old minute. The home screen calls this once a minute with the
 * screensaver's settings it has read anyway; the shell's {@code ADHAN_RESCHEDULE} does the same at once.
 */
public final class AdhanSync {
    private AdhanSync() { }

    /**
     * Sets the alarm again when the place, zone, adjustments or method in this fragment are not the ones it was last set from. The fragment is
     * null when the read failed or only an old copy of it is left (the ticket is the one taken before that read began): then the alarm stays as it was set and the remembered place serves the rest.
     */
    public static void onConfig(Context c, String fragment, long ticket) {
        Place p = Place.get(c, fragment, ticket);   // a null fragment: the last good place
        PrayerTimes.refreshIfDue(c, p);   // Aladhan's times for today, once the TV is online: the home screen agrees with the page
        Adhan.prefetchIfSkipped(c);   // a recording skipped in standby comes now; nothing is asked when none was skipped
        if (new Prefs(c).adhanOn()) Adhan.keepCheck(c);   // beta 3: the chosen recordings are on the TV before the prayer (its own thread; a hand-off here)
        if (fragment == null) return;   // a failed read says nothing about the alarm
        SharedPreferences sp = c.getSharedPreferences("tilawah", Context.MODE_PRIVATE);
        if (!SchedIdentity.due(sp.getString("sched_identity", ""), p.identity())) return;
        final Context app = c.getApplicationContext();
        final Place fp = p;
        Runnable set = new Runnable() {
            @Override public void run() {
                AdhanScheduler.schedule(app, fp);   // records the identity of the place it is set from
                IqamaScheduler.again(app, fp);   // 4.4: an iqama of the city before never rings in the new one
                DuaScheduler.schedule(app);   // 4.4: a new city, method or minutes move the duas' prayer times too
            }
        };
        // R-560: the home calls this on its UI thread; DuaScheduler asks the screensaver's provider (DuaDays → Place.get) and is synchronized with the
        // adhan-times thread, so it is set on a thread of its own there and never holds the remote's keys
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) new Thread(set, "adhan-sync").start(); else set.run();
    }

    /** 4.5: the family's answer to «العيد بكرة؟» moved the Hijri day: the duas' alarm only, the adhan's times are the same. Off the UI thread. */
    public static void duas(Context app) { DuaScheduler.schedule(app); }

    /** The shell asks (and 4.4 «نسخة احتياطية» after a restore): whatever the settings say now, set the alarm for it. */
    public static void reschedule(Context c) {
        Place p = Place.get(c);
        AdhanScheduler.schedule(c, p);
        IqamaScheduler.again(c, p);
        DuaScheduler.schedule(c);
    }
}
