package sa.urtv.home.setup;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/**
 * The in-app safety switch of the home switch: an alarm that fires {@link SetupRevertReceiver} after a few minutes, which puts the stock home back
 * unless the switch was confirmed (disarm). It lives in this app, not in a background job started over ADB (some TVs end those with the session).
 * An alarm is lost when the TV restarts or the app is force-stopped: the deadline is also on disk (home-deadline.txt) and {@link SetupBootReceiver}
 * and the setup screen set it again (see {@link SetupRecovery}).
 */
final class SetupDeadman implements SetupEngine.Deadman {
    private final Context context;
    private boolean exact = true;

    SetupDeadman(Context c) { context = c.getApplicationContext(); }

    /** 4.4: the trial's own time limit is another alarm than the give-back's, so ending one never ends the other; it carries the number of the trial it was set for (HomeBook.due's word) */
    static final String TRIAL = "trial";
    private static final int GIVE_BACK = 71, OF_TRIAL = 72;

    private PendingIntent intent(int alarm, String word) {
        Intent i = new Intent(context, SetupRevertReceiver.class).putExtra(TRIAL, word);
        return PendingIntent.getBroadcast(context, alarm, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** False when no alarm could be set at all: the home switch then does not start. */
    @Override public boolean arm(int seconds) { return armRecovery(seconds, ""); }
    boolean armRecovery(int seconds, String word) { return arm(seconds, GIVE_BACK, word); }
    boolean armTrial(int seconds, String trial) { return arm(seconds, OF_TRIAL, trial); }

    private boolean arm(int seconds, int alarm, String word) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return false;
        long at = android.os.SystemClock.elapsedRealtime() + seconds * 1000L;   // R-1769: a TV that sets its clock meanwhile neither calls it early nor hours late
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                exact = false;   // Android 12 and newer without the exact-alarm permission: it can be minutes late
                am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, intent(alarm, word));
            } else {
                exact = true;
                am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, intent(alarm, word));
            }
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    @Override public boolean exact() { return exact; }

    @Override public void disarm() {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(intent(GIVE_BACK, ""));
    }

    void disarmTrial() {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(intent(OF_TRIAL, ""));   // extras do not count for which alarm it is
    }
}
