package sa.urtv.home.tilawah;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

/** «قبل المغرب»: two alarms of its own (the adhan's stands only when the adhan is wanted): the minute of Maghrib, and the latest end of a quiet, which also ends one whose process is gone. */
public class MaghribReceiver extends BroadcastReceiver {
    static final String MINUTE = "sa.urtv.home.MAGHRIB_MINUTE", OVER = "sa.urtv.home.MAGHRIB_OVER", EXTRA_DUE = "due";
    private static final int REQUEST = 61, REQUEST_OVER = 62;

    /** set again whenever the adhan's is (AdhanScheduler.schedule: a new day, other times, a boot, a clock change, an update). Off: nothing but one look at the setting */
    static void schedule(Context c, Place place) { schedule(c, place, false); }

    /** done: today's minute was just answered, whatever came of it */
    private static void schedule(Context c, Place place, boolean done) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        if (!MaghribSettings.on(c) || !MaghribSettings.hush(c)) {
            PendingIntent old = PendingIntent.getBroadcast(c, REQUEST, new Intent(c, MaghribReceiver.class).setAction(MINUTE), PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
            if (old != null) { am.cancel(old); old.cancel(); }
            return;
        }
        long now = System.currentTimeMillis(), today = PrayerTimes.today(c, place).at[PrayerTimes.MAGHRIB];
        long at = now < today || !done && MaghribRule.due(now, today) ? today : PrayerTimes.tomorrow(c, place).at[PrayerTimes.MAGHRIB];   // another schedule in the very minute does not take the alarm away from under it
        PendingIntent p = PendingIntent.getBroadcast(c, REQUEST, new Intent(c, MaghribReceiver.class).setAction(MINUTE).putExtra(EXTRA_DUE, at), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            if (AdhanScheduler.exactAllowed(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC, at, p); else am.setAndAllowWhileIdle(AlarmManager.RTC, at, p);   // RTC: a TV that sleeps is never woken for this
        } catch (SecurityException e) { am.setAndAllowWhileIdle(AlarmManager.RTC, at, p); }
    }

    /** the latest end, by the time since the TV started: no clock change moves it. False when Android gives no exact alarm: then nothing may be muted */
    static boolean end(Context c, long ms) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null || !AdhanScheduler.exactAllowed(c)) return false;
        try { am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + ms, over(c)); return true; } catch (RuntimeException e) { return false; }
    }

    static void noEnd(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(over(c));
    }

    private static PendingIntent over(Context c) {
        return PendingIntent.getBroadcast(c, REQUEST_OVER, new Intent(c, MaghribReceiver.class).setAction(OVER), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override public void onReceive(final Context context, final Intent intent) {
        final Context c = context.getApplicationContext();
        final PendingResult word = goAsync();   // the questions to the screensaver and the first two seconds are not for the main thread, and the process stays awake for them
        new Thread(() -> {
            try {
                if (OVER.equals(intent.getAction())) MaghribQuiet.over(c);
                else if (MINUTE.equals(intent.getAction())) {
                    long due = intent.getLongExtra(EXTRA_DUE, 0);
                    Place place = Place.get(c);
                    boolean moved = Math.abs(PrayerTimes.today(c, place).at[PrayerTimes.MAGHRIB] - due) > 1000;   // the times changed meanwhile: the new alarm says it
                    if (!moved && sa.urtv.home.MaghribNow.city(c) && !sa.urtv.home.MaghribNow.clockOff(c) && MaghribQuiet.minute(c, due)) SystemClock.sleep(MaghribRule.LOOK + 1500);
                    schedule(c, place, true);
                }
            } catch (RuntimeException e) { android.util.Log.w("UrTVAdhan", "maghrib: " + e.getClass().getSimpleName()); }
            finally { word.finish(); }
        }, "maghrib-alarm").start();
    }
}
