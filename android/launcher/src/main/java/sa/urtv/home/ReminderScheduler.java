package sa.urtv.home;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/**
 * One alarm for the next reminder, the way the adhan's is (tilawah/AdhanScheduler): exact when Android allows it, and put back after a reboot,
 * a clock change, an app update, and whenever the tasks change (the receiver below, the screensaver's «SETTINGS_CHANGED» reaches it through
 * the home). The alarm does not wake a TV in standby: a card is only for a screen that is on.
 */
public final class ReminderScheduler {
    static final String ACTION = "sa.urtv.home.REMINDER_ALARM";
    private static final int REQUEST = 48;   // the adhan's is 47

    private ReminderScheduler() { }

    /** The alarm for the next card; none when there is no reminder ahead. `retryAt` > 0 puts it there instead (the adhan is playing: the card waits); 0: nothing waits any more. */
    static synchronized void schedule(Context c, long retryAt) {
        waits(c).edit().putLong(WAITS, retryAt).apply();
        set(c, retryAt);
    }

    /** the tasks changed, a reboot, a clock change: a card that waits for the adhan keeps its minute (R-1703: a task added from the phone just then lost it) */
    public static synchronized void schedule(Context c) { set(c, waiting(waits(c).getLong(WAITS, 0), System.currentTimeMillis())); }

    private static final String WAITS = "waits_until";
    private static android.content.SharedPreferences waits(Context c) { return c.getApplicationContext().getSharedPreferences("reminders", Context.MODE_PRIVATE); }

    /** the waiting card's time when it is still good: at most a few minutes away (a clock set back) or over (a TV that was off) */
    static long waiting(long at, long now) { return at > 0 && Math.abs(at - now) <= 5 * 60_000L ? at : 0; }

    private static void set(Context c, long retryAt) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        long at = retryAt > 0 ? retryAt : ReminderPlan.next(ReminderStore.read(c), System.currentTimeMillis());
        PendingIntent pending = pending(c);
        if (at <= 0) { am.cancel(pending); return; }
        try {
            if (!exactAllowed(c)) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending);   // may be late: the card shows when it arrives
            else if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending);
            else am.setExact(AlarmManager.RTC_WAKEUP, at, pending);
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending);
        }
    }

    // 4.3.4 QA-3: the home's return asks for a reschedule that the reminder card's background read then does (never on the UI thread)
    private static final java.util.concurrent.atomic.AtomicBoolean SOON = new java.util.concurrent.atomic.AtomicBoolean();
    static void scheduleSoon() { SOON.compareAndSet(false, true); }
    static boolean takeSoon() { return SOON.getAndSet(false); }

    static boolean exactAllowed(Context c) {
        if (Build.VERSION.SDK_INT < 31) return true;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        return am != null && am.canScheduleExactAlarms();
    }

    private static PendingIntent pending(Context c) {
        Intent intent = new Intent(c, ReminderReceiver.class).setAction(ACTION);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(c, REQUEST, intent, flags);
    }
}
