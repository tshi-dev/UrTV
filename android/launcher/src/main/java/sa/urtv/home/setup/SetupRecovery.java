package sa.urtv.home.setup;

import android.content.Context;

/**
 * Puts the stock home back when a home switch was cut off or its safety switch fired. One short attempt per call, run from the alarm, from the TV's
 * start and from the setup screen. Before each attempt the next alarm is already set, with a growing wait (30 s, 1, 2, 4, 8, 10 minutes), so an attempt
 * that is cut short (the TV is not up yet, ADB does not answer, the process is killed) is tried again until the stock home is CHECKED; only then
 * the journal says «restored» and the alarm is cancelled (SetupEngine.recoverIfCutOff).
 */
final class SetupRecovery {
    private SetupRecovery() { }

    private static final HomeBook.Tries TRIES = new HomeBook.Tries();

    static final String GAVE_UP_NOTICE = "الشاشة الأصلية ما رجعت، افتح إعداد تلفزيوني";

    /** True after the automatic attempts ran out: the person is told, at every start of the home and in the setup screen, until it is dealt with. */
    static boolean gaveUp(Context c) { return HomeBook.Tries.written(new FileStore(c)) >= HomeBook.Tries.CAP; }

    /** True when there is a switch to recover (the journal says «switching»), or 4.4 the rescue still owes the give-back (HomeTrust.owed). Never during a trial's own time. */
    static boolean pending(Context c) {
        FileStore f = new FileStore(c);
        HomeTrust t = HomeState.read(c);
        if (t.state == HomeTrust.State.TRIAL) return false;
        String j = f.get("home-switch.json");
        return t.owed() || j != null && j.contains("\"state\": \"switching\"");
    }

    /** One attempt. Returns the engine's result, or null when there was nothing to do or the TV did not answer. */
    static SetupEngine.Result attempt(Context c, SetupEngine.Out out) { return attempt(c, 0, out); }

    /** {@code approvalMs}: how long to wait for «السماح» where the TV does not know our key: only for a person who is there (Rescue.askMs); 0: no question */
    static SetupEngine.Result attempt(Context c, int approvalMs, SetupEngine.Out out) {
        FileStore store = new FileStore(c);
        if (!pending(c)) { new SetupDeadman(c).disarm(); return null; }
        HomeSwitch.Seen was = new HomeSwitch.Seen(store.trust(), "");
        int wait = TRIES.next(store, was.trust.get("id"));
        if (wait >= 0) new SetupDeadman(c).arm(wait); else new SetupDeadman(c).disarm();    // the next try is set before this one starts
        try (SetupSession s = SetupSession.openAny(c, approvalMs, null, out)) {
            SetupEngine.Result r = was.trust.mayTake() ? s.engine.recoverIfCutOff() : s.engine.rescueBack(was);
            if (r != null && r.status == SetupEngine.Status.DONE) HomeState.paid(c);
            if (r != null && !pending(c)) {
                new SetupDeadman(c).disarm();   // only now: a give-back that is not written as paid is tried again
                TRIES.over(store);
                SetupRunner.get().changed();   // the done screen says what Home is now
                SetupSession.keepKey(c);
            }
            return r;
        } catch (Exception e) {
            if (was.trust.owed()) HomeState.paid(c);   // Android itself may say that all is back already (the setup's own connection did it)
            return null;    // the TV did not answer: the alarm set above tries again
        }
    }

    /** After a restart or a start of the setup screen: the alarm comes back at the saved deadline (at once when it is past). */
    static void rearmFromDisk(Context c) {
        if (!pending(c)) return;
        FileStore store = new FileStore(c);
        long deadline = 0;
        try { deadline = Long.parseLong(String.valueOf(store.get("home-deadline.txt")).trim()); } catch (NumberFormatException ignored) { }
        long left = (deadline - System.currentTimeMillis()) / 1000;
        new SetupDeadman(c).arm((int) Math.max(5, Math.min(left, 300)));
    }
}
