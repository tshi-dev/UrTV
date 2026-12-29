package sa.urtv.home.tilawah;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** 4.4 «الإقامة»: one alarm at the next iqama, set by the adhan's alarm when it goes off (IqamaPlan.at); none is made up after a reboot.
 * Another city, other minutes: the one that waits is of the times before, so it is taken away and set again (again()). */
final class IqamaScheduler {
    private IqamaScheduler() { }

    static final String ACTION = "sa.urtv.home.IQAMA_ALARM";
    static final String EXTRA_DUE = "due", EXTRA_PRAYER = "prayer";
    private static final int REQUEST = 53;

    /** the times or the minutes changed between an adhan and its iqama: the old alarm goes, and a new one comes only when an iqama is still ahead. Off the UI thread. */
    static synchronized void again(Context c, Place place) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        am.cancel(pending(c, 0, -1));
        Prefs prefs = new Prefs(c);
        if (!IqamaPlan.wanted(prefs.iqamaSound(), prefs.iqamaNotice())) return;
        java.util.Calendar cal = java.util.Calendar.getInstance(sa.urtv.home.ZoneFix.zone(place.tz), java.util.Locale.US);
        boolean friday = cal.get(java.util.Calendar.DAY_OF_WEEK) == java.util.Calendar.FRIDAY;
        long[] at = PrayerTimes.today(c, place).at;
        int p = IqamaPlan.waiting(at, System.currentTimeMillis(), friday, prefs.iqamaMinutes());
        if (p >= 0) set(c, p, IqamaPlan.at(p, at[p], friday, prefs.iqamaMinutes()));
    }

    /** how long a held arrow is waited for */
    private static final long SETTLE_MS = 300;
    /** one is on its way that has not read the minutes yet */
    private static final java.util.concurrent.atomic.AtomicBoolean COMING = new java.util.concurrent.atomic.AtomicBoolean();

    /** the same from a screen: on one thread, once for a held arrow (R-1630); it reads the minutes as they are then, and a change after that reading has its own turn after it */
    static void againSoon(Context c) {
        if (!COMING.compareAndSet(false, true)) return;
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            android.os.SystemClock.sleep(SETTLE_MS);
            synchronized (COMING) {   // one at a time, the later one last
                COMING.set(false);
                try { again(app, Place.get(app)); } catch (RuntimeException ignored) { }
            }
        }, "iqama-again").start();
    }

    private static PendingIntent pending(Context c, long at, int prayer) {
        Intent i = new Intent(c, IqamaReceiver.class).setAction(ACTION).putExtra(EXTRA_DUE, at).putExtra(EXTRA_PRAYER, prayer);
        return PendingIntent.getBroadcast(c, REQUEST, i, PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
    }

    static void set(Context c, int prayer, long at) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null || at <= System.currentTimeMillis()) return;
        PendingIntent p = pending(c, at, prayer);
        try {
            if (AdhanScheduler.exactAllowed(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
        }
    }
}
