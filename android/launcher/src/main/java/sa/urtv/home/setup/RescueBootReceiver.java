package sa.urtv.home.setup;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

/**
 * 4.4: the TV started: in the rescue's own process. A trial that was not finished is a failed one (the plug was pulled: maybe the remote was dead); a give-back still owed goes on.
 * R-735: the factory interface's restore (BootGuard) is decided and done here too: a home that dies at every start took its own process' receiver with it.
 */
public class RescueBootReceiver extends BroadcastReceiver {
    /** a restore the TV's adb did not answer is asked again after this, while the broadcast has time: at the start of the TV its adb may come later than we do */
    private static final int ADB_AGAIN_MS = 5_000;

    @Override public void onReceive(Context context, Intent intent) {
        final Context app = context.getApplicationContext();
        final long until = SystemClock.elapsedRealtime() + Rescue.ADB_MS;
        SetupRevertReceiver.work(this, "rescue-boot", new SetupRevertReceiver.Work() { @Override public void run(Runnable end) {
            boolean restore = factoryGuard(app);
            HomeStateProvider.settle(app);
            HomeState.held(app);   // this start is counted, also when our home is not the TV's home
            HomeBook.Due due = HomeState.book(app).due("");
            if (due == HomeBook.Due.RECOVER && !HomeState.read(app).mayAnswer() && SetupRecovery.pending(app)) SetupRecovery.attempt(app, new SetupEngine.Out() { @Override public void line(String text) { } });
            if (restore && due != HomeBook.Due.RESCUE && due != HomeBook.Due.LATER) factoryRestore(app, until);   // else the rescue gives Home back itself: never the two at once
            Rescue.on(app, due, false, end);
        } });
    }

    /**
     * While the stock interface is off (SetupEngine.FACTORY says «on»): this boot is counted by BootGuard from the last one (did our home live, did our process crash). True: two failed
     * boots in a row, the factory interface comes back now. A second broadcast of the same start counts nothing and restores nothing.
     */
    private static boolean factoryGuard(Context app) {
        try {
            if (!SetupHook.factoryOff(app)) return false;
            FileStore store = new FileStore(app);
            try (java.io.Closeable l = store.lock(BootGuard.LOCK, BootGuard.LOCK_MS)) {   // our home may write that it lived at the same time
                BootGuard.State prev = BootGuard.State.parse(store.get(BootGuard.FILE));
                long now = System.currentTimeMillis();
                BootGuard.Decision d = BootGuard.onBoot(prev, BootGuard.crashes(SetupBootReceiver.crashesSince(app, prev.bootAt), store.get(BootGuard.DREW), prev, HomeState.broke(app, prev.bootAt)), now, HomeState.boot(app));
                store.put(BootGuard.FILE, d.state.text());
                return d.restore;
            }
        } catch (Exception e) {
            return false;   // the boot must not be broken by this
        }
    }

    /** SetupEngine.restoreFactory over the TV's own ADB (the key is kept while the step is on). One that did not finish is tried again at the next boot: the count stays at the limit */
    private static void factoryRestore(Context app, long until) {
        while (true) {
            try (SetupSession s = SetupSession.openAny(app, 0, null, new SetupEngine.Out() { @Override public void line(String text) { } })) {
                SetupEngine.Result r = s.engine.restoreFactory();
                if (r.status == SetupEngine.Status.DONE) { new FileStore(app).put(BootGuard.FILE, BootGuard.fresh(System.currentTimeMillis()).text()); SetupSession.dropKey(app); }
                return;
            } catch (Exception e) {
                if (SystemClock.elapsedRealtime() + ADB_AGAIN_MS >= until) return;   // the TV did not answer (ADB off): the next boot tries again
            }
            SystemClock.sleep(ADB_AGAIN_MS);
        }
    }
}
