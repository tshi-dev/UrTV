package sa.urtv.home.setup;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * The safety switch fired: if a home switch was left half done and Home is not ours, the stock home is put back (SetupRecovery). One short
 * attempt; the next alarm is set before it starts, so a cut-short attempt is tried again (SetupEngine.recoverIfCutOff keeps «switching»
 * until the stock home is checked). 4.4: in the rescue's own process. During a trial of our home (HomeTrust) it is the trial's time limit: nobody finished it, so the rescue;
 * an alarm of another trial than the one written there does nothing at all.
 */
public class SetupRevertReceiver extends BroadcastReceiver {
    /** Android ends a receiver's process that is not needed any more: the broadcast is held until the work is done, but never longer than this (Android's own limit is 60 s) */
    static final int HOLD_MS = 55_000;

    interface Work { void run(Runnable end); }

    /** the work on a thread, with the broadcast held until {@code end} runs, the work throws, or the time is up; whatever is left then is the next alarm's */
    static void work(BroadcastReceiver r, String name, final Work w) {
        final PendingResult pending = r.goAsync();
        final java.util.concurrent.atomic.AtomicBoolean ended = new java.util.concurrent.atomic.AtomicBoolean();
        final Runnable end = new Runnable() { @Override public void run() { if (ended.compareAndSet(false, true) && pending != null) pending.finish(); } };
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(end, HOLD_MS);
        new Thread(new Runnable() { @Override public void run() {
            try { w.run(end); } catch (RuntimeException e) { end.run(); }
        } }, name).start();
    }

    @Override public void onReceive(Context context, Intent intent) {
        final Context app = context.getApplicationContext();
        final String trial = intent == null || intent.getStringExtra(SetupDeadman.TRIAL) == null ? "" : intent.getStringExtra(SetupDeadman.TRIAL);
        work(this, "setup-revert", new Work() { @Override public void run(Runnable end) {
            switch (HomeState.book(app).due(trial)) {
                case RESCUE: HomeStateProvider.changed(app); Rescue.go(app, false, end); return;
                case RECOVER:
                    if (HomeState.read(app).owed()) Rescue.openStockOnce(app);
                    SetupRecovery.attempt(app, new SetupEngine.Out() { @Override public void line(String text) { } });
                    break;
                default: break;
            }
            end.run();
        } });
    }
}
