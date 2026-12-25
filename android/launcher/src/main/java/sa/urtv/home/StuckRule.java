package sa.urtv.home;

/**
 * R-714 (24 Dec 2026, the owner: «if our software stops, it must never be a blank screen»): when is a page of ours that is in front given up? Asked every TICK_MS by a thread that
 * is not the page's own (StuckWatch). A page whose thread answers is fine. One that does not answer for LIMIT ticks is stuck: nothing it shows will ever change and no key
 * works. The first picture may take longer on a slow TV (FIRST_LIMIT; not when a start failed already), and while the setup works nothing is ended for a long time (BUSY_LIMIT). A page that answers but
 * never drew its first picture with the screen on is as black as a stuck one (NO_PICTURE ticks). A tick that itself came late says the whole TV is busy: it is not
 * counted. No Android in here: tests/StuckRun.java.
 */
final class StuckRule {
    static final long TICK_MS = 2_000, LATE_MS = 1_000;
    static final int LIMIT = 12, FIRST_LIMIT = 20, BUSY_LIMIT = 90, NO_PICTURE = 25;
    /** the process's own start, before any page: no picture is late yet, and a slow TV has more to do */
    static final int START_LIMIT = 30;

    static final int FINE = 0, STUCK = 1, NO_FRAME = 2, NO_START = 3;

    private int silent, dark;
    private long silentSince, darkSince;

    /** the page left the front, or another came: from the beginning */
    void reset() { silent = dark = 0; }

    /** @return FINE, STUCK or NO_FRAME */
    int tick(boolean answered, boolean drew, boolean suspect, boolean setupRuns, long took, long now) {
        if (answered) silent = 0;
        if (took > TICK_MS + LATE_MS) return FINE;   // the TV has no time for us either
        if (!answered) {
            if (silent++ == 0) silentSince = now - took;
            return silent >= (setupRuns ? BUSY_LIMIT : drew || suspect ? LIMIT : FIRST_LIMIT) ? STUCK : FINE;
        }
        if (drew) dark = 0; else if (dark++ == 0) darkSince = now - took;
        return dark >= NO_PICTURE ? NO_FRAME : FINE;
    }

    /** when it stopped answering, or since when it answers with nothing drawn */
    long since() { return silent > 0 ? silentSince : darkSince; }

    /** worth asking whether the screen is on (a question to Android) only now */
    boolean near() { return silent >= LIMIT - 1 || dark >= NO_PICTURE - 1; }
}
