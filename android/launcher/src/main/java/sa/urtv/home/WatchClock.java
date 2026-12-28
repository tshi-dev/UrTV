package sa.urtv.home;

/**
 * The clock «وقت المشاهدة» counts by, with no Android in it (tests/WatchRuleRun.java runs it). A child who moves the TV's clock forward must not
 * get a new day, and one who moves it back must not get hours: so the time is kept from the time since the TV started, which nobody can set,
 * and the clock on the wall is only believed when the TV itself takes it from the network and it moved by itself, or after a parent's own word
 * (trust). Over a restart, where the time since the start begins again, the wall clock counts less what we know it was moved by, and never
 * says a time before the last one we saw. A TV that starts with an old time (no battery for its clock) is taken to have been off for no time at
 * all (guess), until the network says how late it really is: that is time that went by, never time to give back.
 */
final class WatchClock {
    /** less than this is a clock being a little off, not one that was moved */
    static final long JUMP = 2 * 60_000L;

    /** the time we trust at the last look, as System.currentTimeMillis() counts; 0: never looked */
    long at;
    /** the time since the TV started, at the last look */
    long up;
    /** which start of the TV it was (Settings.Global.BOOT_COUNT); 0: not known */
    int boot;
    /** how far the TV's clock stands ahead of ours (somebody moved it by hand) */
    long shift;
    /** the TV took its time from the network then */
    boolean auto;
    /** since a restart the time is only the earliest it can be: the TV's own clock said one from before our last look */
    boolean guess;
    /** how long the TV was off, when this look is the one that found it out; else 0. Not kept */
    long off;

    /** What time is it: keeps it in `at`. Returns how far a jump we believed moved us (the network set the clock right), 0 when none. */
    long look(long wall, long upNow, int bootNow, boolean autoNow) {
        long moved = 0;
        off = 0;
        if (at == 0) {
            at = wall;
            shift = 0;
        } else if (boot == bootNow && upNow >= up) {
            long expect = at + (upNow - up), d = wall - expect;
            if (Math.abs(d) <= JUMP) {
                at = autoNow ? wall : expect;
                if (autoNow) guess = false;
            } else if (autoNow && auto && Math.abs(d - shift) > JUMP) {   // it moved by itself, to a new place: the network's word
                at = wall;
                if (guess && d > 0) off = d; else moved = d;
                guess = false;
            } else {
                at = expect;
            }
            shift = wall - at;
        } else {   // the TV has started again: it was off for a while, and only the wall clock can say how long
            long floor = at + Math.max(0, upNow), kept = Math.abs(shift) > JUMP ? wall - shift : wall;
            long best = Long.MAX_VALUE;
            if (kept >= floor) best = kept;
            if (autoNow && wall >= floor) best = Math.min(best, wall);
            guess = best == Long.MAX_VALUE;
            at = guess ? floor : best;
            off = at - floor;
            shift = wall - at;
        }
        if (Math.abs(shift) <= JUMP && autoNow) shift = 0;
        up = upNow;
        boot = bootNow;
        auto = autoNow;
        return moved;
    }

    /** The time a look now would say, changing nothing. */
    long now(long wall, long upNow, int bootNow, boolean autoNow) {
        WatchClock c = copy();
        c.look(wall, upNow, bootNow, autoNow);
        return c.at;
    }

    /** A parent's own word (the PIN, or no PIN at all): the clock on the wall is right. Returns how far that moved us. */
    long trust(long wall) {
        long d = wall - at;
        at = wall;
        shift = 0;
        guess = false;
        return d;
    }

    WatchClock copy() {
        WatchClock c = new WatchClock();
        c.at = at; c.up = up; c.boot = boot; c.shift = shift; c.auto = auto; c.guess = guess;
        return c;
    }
}
