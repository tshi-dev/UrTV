package sa.urtv.home.setup;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 4.4: the TV started: in the rescue's own process. A trial that was not finished is a failed one (the plug was pulled: maybe the remote was dead); a give-back still owed goes on */
public class RescueBootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        final Context app = context.getApplicationContext();
        final PendingResult pending = goAsync();
        new Thread(new Runnable() { @Override public void run() {
            Runnable end = new Runnable() { @Override public void run() { if (pending != null) pending.finish(); } };
            try { boot(app, end); } catch (RuntimeException e) { end.run(); }
        } }, "rescue-boot").start();
    }

    private static void boot(Context app, Runnable end) {
        HomeStateProvider.settle(app);
        HomeState.held(app);   // this start is counted, also when our home is not the TV's home
        FileStore f = new FileStore(app);
        HomeTrust raw = HomeTrust.parse(f.get(HomeTrust.FILE)), now = HomeState.read(app);
        if (raw.state == HomeTrust.State.TRIAL && now.state == HomeTrust.State.FAILED) { Rescue.start(app, now.get("why"), false, end); return; }
        if (!now.mayTake() && now.state != HomeTrust.State.TRIAL && SetupRecovery.pending(app)) SetupRecovery.attempt(app, new SetupEngine.Out() { @Override public void line(String text) { } });
        end.run();
    }
}
