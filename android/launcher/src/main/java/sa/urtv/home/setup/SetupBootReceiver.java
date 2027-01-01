package sa.urtv.home.setup;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * The TV has started again: an alarm is gone with the old boot, so a home switch that was cut off (the journal says «switching») gets its safety switch
 * back at the saved deadline, and the first attempt to put the stock home back is made now. A full setup run that was cut off by the restart (the
 * measurement restarts the TV on purpose) goes on from its step pointer (SetupRunner.resume, after the home is dealt with). Only the system can send
 * BOOT_COMPLETED to it.
 */
public class SetupBootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        final Context app = context.getApplicationContext();
        final PendingResult pending = goAsync();   // F133: ONE goAsync for the whole boot (a second call returns null): every task holds the same count
        final AsyncCount count = new AsyncCount(pending == null ? null : new Runnable() { @Override public void run() { pending.finish(); } });
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(count::end, SetupRevertReceiver.HOLD_MS);   // R-1764: giving a home back can wait for the TV longer than Android's 60 s for a broadcast
        try {
            count.hold();
            try {
                new Thread(new Runnable() {
                    @Override public void run() {
                        try { atBoot(app, count); } finally { count.release(); }
                    }
                }, "setup-boot").start();
            } catch (RuntimeException | OutOfMemoryError e) {
                count.release();   // no thread to be had: its hold is not kept
            }
        } finally {
            count.release();   // onReceive's own hold: the broadcast ends when the last task does
        }
    }

    /**
     * R-1467: every look of the boot, one after another, on ONE thread that holds the broadcast: they read files and ask Android and the add-on, and the thread that draws has the home's first
     * picture to make at that very moment. Nothing here touches a view; what must be said on the screen goes to the main thread by itself (SetupHook).
     */
    private void atBoot(final Context app, final AsyncCount count) {
        homeGuard(app);   // the first of them. (the factory step's own count is RescueBootReceiver's, R-735)
        SetupHook.tellWatch(app);   // 4.4: the add-on's watch knows the person's home after a restart
        SetupHook.roleAtBoot(app);   // 4.4 (R-401): the holder read again and logged; the role given back once, else the home says so once
        SetupHook.reapplyIfLost(app);   // 4.4: the TV took the HOME role back by itself: given back once (after roleAtBoot, which marks its own try: never twice)
        SaverKeep.atBoot(app);   // 4.4 (R-475): the screensaver the person chose (ours) put back once if the TV reset it, else said once
        bootHome(app, count);   // 4.4 (R-410): «ابدأ بالرئيسية بعد التشغيل» (on by default on Changhong and Skyworth: they boot into Live TV after a power cut): our home in front a few seconds after the boot
        try {   // a planned restart, or (4.3.3) one nobody asked for in the middle of the run: it goes on from its pointer (its own thread; it waits for a pending home first)
            if (SetupRunner.resumeAtBoot(new FileStore(app))) SetupRunner.get().resume(new SetupHost(app));
        } catch (java.io.IOException | RuntimeException ignored) {
            // the boot must not be broken by this: «جهّز كل شي» still goes on from the pointer
        }
        if (!SetupRecovery.pending(app) || !HomeState.mayTake(app)) return;   // 4.4: a trial that was cut, or a give-back still owed, is RescueBootReceiver's
        SetupRecovery.rearmFromDisk(app);
        SetupRecovery.attempt(app, new SetupEngine.Out() { @Override public void line(String text) { } });
    }

    /** R-410: our home in front a few seconds after the boot, when the setting is on and the person's home is ours (never during a setup or a pending switch) */
    private void bootHome(final Context app, final AsyncCount count) {
        try {
            final FileStore st = new FileStore(app);
            final boolean busy = SetupRecovery.pending(app) || SetupRunner.awaitingRestart(st) || SetupRunner.cutByRestart(st);   // read only (the resume call counts a resume)
            final boolean ours = ("1".equals(String.valueOf(new FileStore(app).get(SetupEngine.HOME_WANTED)).trim()) || SetupHook.oursIsDefault(app)) && HomeState.mayTake(app);
            if (!sa.urtv.home.BootHome.on(app)) return;
            count.hold();
            try { new Thread(new Runnable() {
                @Override public void run() {
                    try { Thread.sleep(sa.urtv.home.BootHome.DELAY_MS); sa.urtv.home.BootHome.bring(app, ours, busy); }
                    catch (InterruptedException | RuntimeException ignored) { }
                    finally { count.release(); }
                }
            }, "boot-home").start(); } catch (RuntimeException | OutOfMemoryError e) { count.release(); }   // no thread to be had: its hold is not kept
        } catch (Exception ignored) {
            // the boot must not be broken by this
        }
    }

    /**
     * 4.4: the home's own check. While our home is the TV's Home (and «تخلّص من واجهة المصنع» is off: that has its own restore), a boot where our home never came up
     * and our process crashed counts (Android 11+; an older TV cannot say, and a boot with no home of ours is not counted there: someone may go straight to HDMI);
     * two in a row and the next time our app runs it offers «رجّع الواجهة الأصلية» first. Nothing is changed by itself.
     */
    private void homeGuard(Context app) {
        try {
            FileStore store = new FileStore(app);
            String f = store.get(SetupEngine.FACTORY);
            if (f != null && f.startsWith("on")) return;
            android.content.pm.ResolveInfo ri = app.getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            if (ri == null || ri.activityInfo == null || !app.getPackageName().equals(ri.activityInfo.packageName)) return;
            BootGuard.State prev = BootGuard.State.parse(store.get(SetupHook.HOME_GUARD));
            BootGuard.Decision d = BootGuard.onBoot(prev, Math.max(0, crashesSince(app, prev.bootAt)), System.currentTimeMillis(), HomeState.boot(app));
            store.put(SetupHook.HOME_GUARD, d.state.text());
            if (d.restore) store.put(SetupHook.STOCK_OFFER, "1 " + System.currentTimeMillis() + "\n");
        } catch (Exception ignored) {
            // the boot must not be broken by this
        }
    }

    /** how many times our process crashed (or was not answering) since {@code since}; -1 when this Android cannot say (before 11) */
    static int crashesSince(Context c, long since) {
        if (android.os.Build.VERSION.SDK_INT < 30) return -1;
        try {
            android.app.ActivityManager am = (android.app.ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
            int n = 0;
            for (android.app.ApplicationExitInfo e : am.getHistoricalProcessExitReasons(c.getPackageName(), 0, 20)) {
                int r = e.getReason();
                if (e.getTimestamp() > since && (r == android.app.ApplicationExitInfo.REASON_CRASH || r == android.app.ApplicationExitInfo.REASON_CRASH_NATIVE
                        || r == android.app.ApplicationExitInfo.REASON_ANR || r == android.app.ApplicationExitInfo.REASON_INITIALIZATION_FAILURE || sa.urtv.home.CrashLoopStore.signed(e))) n++;   // signed: R-718, our home ended itself because it failed
            }
            return n;
        } catch (RuntimeException e) {
            return -1;
        }
    }
}
