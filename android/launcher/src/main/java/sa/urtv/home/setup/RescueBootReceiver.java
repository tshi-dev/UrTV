package sa.urtv.home.setup;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 4.4: the TV started: in the rescue's own process. A trial that was not finished is a failed one (the plug was pulled: maybe the remote was dead); a give-back still owed goes on */
public class RescueBootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        final Context app = context.getApplicationContext();
        SetupRevertReceiver.work(this, "rescue-boot", new SetupRevertReceiver.Work() { @Override public void run(Runnable end) {
            HomeStateProvider.settle(app);
            HomeState.held(app);   // this start is counted, also when our home is not the TV's home
            HomeBook.Due due = HomeState.book(app).due("");
            if (due == HomeBook.Due.RECOVER && !HomeState.read(app).mayAnswer() && SetupRecovery.pending(app)) SetupRecovery.attempt(app, new SetupEngine.Out() { @Override public void line(String text) { } });
            Rescue.on(app, due, false, end);
        } });
    }
}
