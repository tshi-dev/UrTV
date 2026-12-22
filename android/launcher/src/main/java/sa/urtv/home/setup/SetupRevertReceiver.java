package sa.urtv.home.setup;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * The safety switch fired: if a home switch was left half done and Home is not ours, the stock home is put back (SetupRecovery). One short
 * attempt; the next alarm is set before it starts, so a cut-short attempt is tried again (SetupEngine.recoverIfCutOff keeps «switching»
 * until the stock home is checked). 4.4: in the rescue's own process. During a trial of our home (HomeTrust) it is the trial's time limit: nobody finished it, so the rescue.
 */
public class SetupRevertReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        final Context app = context.getApplicationContext();
        final PendingResult pending = goAsync();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    HomeTrust raw = HomeTrust.parse(new FileStore(app).get(HomeTrust.FILE)), now = HomeState.read(app);
                    if (raw.state == HomeTrust.State.TRIAL) {
                        long left = now.number("until") - android.os.SystemClock.elapsedRealtime();
                        if (now.state == HomeTrust.State.TRIAL && left > 1000) new SetupDeadman(app).arm((int) (left / 1000) + 1);   // the alarm of an earlier stage
                        else Rescue.start(app, now.state == HomeTrust.State.FAILED ? now.get("why") : "time", false, null);
                        return;
                    }
                    if (!now.mayTake() && Rescue.owed(new FileStore(app))) Rescue.openStockOnce(app);
                    SetupRecovery.attempt(app, new SetupEngine.Out() { @Override public void line(String text) { } });
                } finally {
                    pending.finish();
                }
            }
        }, "setup-revert").start();
    }
}
