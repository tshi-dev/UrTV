package sa.urtv.home.setup;

/**
 * R-1750: Android's own question («السماح بتصحيح USB؟») while a page of ours waits for its answer (no Android in here: tests/TvCleanUseRun.java). «إلغاء» leaves the connection open without
 * a word, so it is read from the window: the question went and no answer came. The two times are the setup's own (SetupRunner.promptCancelled).
 */
final class AskWait {
    private boolean on, covered;
    private long since, closed;

    /** a line to the TV is being opened for somebody who is there; the question may come */
    synchronized void open() { on = true; covered = false; since = closed = 0; }
    /** the question is up, or about to be */
    synchronized void asked(long now) { since = Math.max(1, now); }
    synchronized void over() { on = false; }
    synchronized boolean on() { return on; }

    /** our window has the focus, or something stands over it */
    synchronized void focus(boolean has, long now) {
        if (!on) return;
        if (!has) { covered = true; closed = 0; }
        else if (covered && closed == 0) closed = Math.max(1, now);
    }

    /** answered with «إلغاء», or it never came */
    synchronized boolean cancelled(long now) {
        if (!on || since == 0) return false;
        return closed > 0 ? now - Math.max(closed, since) >= SetupRunner.CANCEL_GRACE_MS : !covered && now - since >= SetupRunner.NO_DIALOG_MS;
    }
}
