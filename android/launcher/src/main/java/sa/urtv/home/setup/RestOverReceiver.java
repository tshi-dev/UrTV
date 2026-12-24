package sa.urtv.home.setup;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

/**
 * R-716: the rest of our home (HomeRest) is over. Where the TV's own home answers the Home key and only the add-on brings ours, the add-on has to hear it: after a no it does not ask again
 * by itself before the next time the screen comes on. In the rescue's process; the TV is not woken for it.
 */
public class RestOverReceiver extends BroadcastReceiver {
    static void in(Context c, long ms) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            am.set(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + ms + 1_000,
                PendingIntent.getBroadcast(c, 0, new Intent(c, RestOverReceiver.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        } catch (RuntimeException ignored) { }
    }

    @Override public void onReceive(Context context, Intent intent) {
        final Context app = context.getApplicationContext();
        SetupRevertReceiver.work(this, "rest-over", new SetupRevertReceiver.Work() { @Override public void run(Runnable end) {
            HomeStateProvider.changed(app);
            for (int i = 0; i < 3 && !sa.urtv.home.Extras.trustChanged(app); i++) SystemClock.sleep(2_000);
            end.run();
        } });
    }
}
