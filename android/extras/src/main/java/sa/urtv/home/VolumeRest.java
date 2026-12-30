package sa.urtv.home;

/**
 * R-1771: when the key filter rests for the volume. With a filter on, Android takes the volume key before the add-on sees it, turns the level one step and hands the key on with its repeats switched
 * off: held, it gives that one step. Nobody tells the add-on of the key, only of the level. So at a step of the level the filter goes for a few seconds, and the next hold runs on by itself; the filter
 * is taken back when the level has stood still (taking it back makes Android forget the keys that are down, so never while it moves). The price is small and short: in those seconds Home is the TV's
 * own, and the window watch brings ours. No Android in here: tests/VolumeRestRun.java.
 */
final class VolumeRest {
    /** the level stood still so long: a person lets go, sees that it was one step, and holds again well within it */
    static final long STILL_MS = 4_000;
    /** the TV's own home came (Home was pressed meanwhile): the filter is back this soon, the key is up by then and the next press is caught */
    static final long HOME_MS = 700;
    /** something moves the level without end (an app that levels the sound): from here on the first short stillness ends it, and at the very end nothing is waited for */
    static final long LONG_MS = 30_000, SHORT_STILL_MS = 700, LONGEST_MS = 45_000;
    /** no flapping: so many rests in so long, then none until the first is that old; and none for so long after one without end */
    static final int MANY = 8;
    static final long MANY_MS = 600_000;
    /** one press of the remote moves the level this much at most; the adhan and an app set theirs in one jump */
    static final int STEP = 2;

    private final long[] began = new long[MANY];   // the last starts, 0: none
    private int next;
    private long since, until, noneBefore;
    private boolean on;

    /** the music's level changed. {@code may}: the filter is on, it may rest here, and no press of ours is down. True: the filter goes now */
    boolean moved(int was, int is, boolean may, long now) {
        if (was < 0 || is < 0 || was == is) return false;
        if (resting(now)) { until = Math.min(since + LONGEST_MS, Math.max(until, now + (now - since >= LONG_MS ? SHORT_STILL_MS : STILL_MS))); return false; }
        if (!may || Math.abs(is - was) > STEP || now < noneBefore) return false;
        if (began[next] != 0 && now - began[next] < MANY_MS) return false;
        began[next] = now;
        next = (next + 1) % MANY;
        since = now;
        until = now + STILL_MS;
        return on = true;
    }

    boolean resting(long now) {
        if (on && now >= until) { on = false; if (now - since >= LONG_MS) noneBefore = now + MANY_MS; }
        return on;
    }

    /** ms until the filter comes back if nothing moves; 0: it does not rest */
    long left(long now) { return resting(now) ? until - now : 0; }

    /** the TV's own home came to the front. True: the filter comes back sooner than it would have */
    boolean home(long now) {
        if (!resting(now) || until <= now + HOME_MS) return false;
        until = now + HOME_MS;
        return true;
    }

    /** the screen went off, or the service ended */
    void stop() { on = false; }
}
