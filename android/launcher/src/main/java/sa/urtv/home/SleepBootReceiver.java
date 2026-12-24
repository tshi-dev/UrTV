package sa.urtv.home;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * The TV has started again: the alarm of «وقت المشاهدة» is gone with the old boot, so a grown-ups' time is forgotten and the children's goes on (SleepTimer, WatchRule),
 * and a cut-short Family DNS check is undone. The TV's clock was set: only the time looks (a clock moved by hand gives nothing). Not exported to apps.
 */
public class SleepBootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        // the look is on a thread of its own: goAsync() keeps the process until it is done (this broadcast may be all it was started for)
        final PendingResult pr = goAsync();
        try {
            SleepTimer.forgetAfterBoot(c, () -> { try { pr.finish(); } catch (RuntimeException ignored) { } });
        } catch (RuntimeException e) {
            pr.finish();
        }
        if (i != null && (Intent.ACTION_TIME_CHANGED.equals(i.getAction()) || Intent.ACTION_TIMEZONE_CHANGED.equals(i.getAction()))) return;
        FamilyDnsAndroid.recover(c);   // a Family DNS check cut short by the reboot: the old setting goes back (no polling, no network)
    }
}
