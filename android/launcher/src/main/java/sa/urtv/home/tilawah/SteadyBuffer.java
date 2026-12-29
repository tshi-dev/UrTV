package sa.urtv.home.tilawah;

/**
 * 4.5 slow and shaky internet: how much sound must be in before a recitation or a station begins, and how much is read ahead. Wait and fill first, then
 * stay steady: never start, stop, start, stop. No Android in it (tests/slow_net_test.py plays ten minutes over sixteen kinds of line with it).
 *
 * - It begins with BASE in. Each time it ran dry the next beginning waits for more (Line.level), so the same line does not run it dry again; twenty
 *   steady minutes give one step back.
 * - While it fills, the line is measured: sound gained for each second waited. A line that brings the sound slower than it is heard is given a longer
 *   start, enough to reach the end (a surah: what is left of it; a station: ten minutes), but nobody waits longer than BUDGET for that.
 * - A surah is read far ahead while memory allows: the bytes are limited (bytes()), so a TV with 1 GB stays as it was.
 */
final class SteadyBuffer {
    /** what one kind of sound has been through on this TV's line since the app started: it outlives a player, a restart of a station and a new pick */
    static final class Line {
        private int level;
        private long steadySince = -1;

        synchronized int level() { return level; }
        synchronized void dry() { level = Math.min(MOST, level + 1); steadySince = -1; }
        /** asked while it plays */
        synchronized void plays(long now) {
            if (steadySince < 0) steadySince = now;
            else if (now - steadySince >= STEADY_MS) { level = Math.max(0, level - 1); steadySince = now; }
        }
        synchronized void silent() { steadySince = -1; }
    }

    static final int MOST = 3;
    static final long STEADY_MS = 20 * 60_000L;
    static final long[] LIVE_BASE = {10_000, 20_000, 30_000, 45_000}, LIVE_BUDGET = {30_000, 45_000, 60_000, 90_000};
    static final long[] FILE_BASE = {5_000, 20_000, 45_000, 90_000}, FILE_BUDGET = {45_000, 120_000, 180_000, 240_000};
    /** a station is made ready for this long, a surah for what is left of it (an hour at most) */
    static final long LIVE_AHEAD_MS = 10 * 60_000L, FILE_AHEAD_MS = 60 * 60_000L;
    /** the most that is read ahead; a file's reading begins again when TOP_UP_MS of it are used */
    static final long LIVE_MAX_MS = 180_000, FILE_MAX_MS = 20 * 60_000L, TOP_UP_MS = 60_000;
    /** shorter than this the line's speed is not known yet */
    private static final long MEASURE_MS = 2_000, SLOW_MS = 8_000;
    /** a surah on a line that is only just fast enough begins with this much */
    private static final long CLOSE_MS = 15_000;

    private final boolean live;
    private final Line line;
    private final long maxBytes;
    private long fillAt = -1, firstAt = -1, firstMs, lastMs;
    private double speed;   // of the filling now: 1 is as fast as it is heard
    private boolean reading = true;
    private volatile boolean slow;

    SteadyBuffer(boolean live, Line line, long maxBytes) { this.live = live; this.line = line; this.maxBytes = maxBytes; }

    static final long ROOM = 16L << 20;

    /** the bytes of sound a TV may hold: 5 MB on a small one (five minutes at 128 kbps, as before), else a twelfth of the app's own memory, 16 MB at most */
    static long bytes(boolean small, long heap) {
        long least = 5L << 20;
        return small ? least : Math.max(least, Math.min(ROOM, heap / 12));
    }

    /**
     * asked again and again while it is silent: may it be heard now?
     * @param inMs   sound that is in, not heard yet
     * @param leftMs what is left of the surah from here (-1: a station, or not known)
     * @param held   the bytes held now
     * @param dry    it ran dry while it played (not a beginning, not a step the person made)
     */
    boolean start(long inMs, long leftMs, long held, boolean dry, long now) {
        if (fillAt < 0) {
            fillAt = now;
            firstAt = -1;
            line.silent();
            if (dry) line.dry();
        }
        if (firstAt < 0 && inMs > 0) { firstAt = now; firstMs = lastMs = inMs; speed = 0; }
        if (firstAt >= 0 && inMs > lastMs && now > firstAt) { lastMs = inMs; speed = (inMs - firstMs) / (double) (now - firstAt); }   // measured when sound came in: a station of four-second pieces is not slow between two of them
        if (!enough(inMs, leftMs, held, now)) return false;
        fillAt = -1;
        return true;
    }

    private boolean enough(long inMs, long leftMs, long held, long now) {
        int l = line.level();
        long base = (live ? LIVE_BASE : FILE_BASE)[l];
        long waited = now - fillAt, measured = firstAt < 0 ? 0 : now - firstAt;
        slow = measured >= SLOW_MS && speed < 0.9;
        if (held >= maxBytes || inMs >= (live ? LIVE_MAX_MS : FILE_MAX_MS)) return true;   // no room for more
        if (inMs < base) return false;
        if (waited >= (live ? LIVE_BUDGET : FILE_BUDGET)[l]) return true;
        if (measured < MEASURE_MS) return true;   // the base came in a moment: a good line
        double wanted = live ? 0.95 : 1;   // a station never comes faster than it is heard
        if (speed >= wanted) return live || speed >= 1.2 || inMs >= CLOSE_MS;
        long ahead = live ? LIVE_AHEAD_MS : leftMs < 0 ? FILE_AHEAD_MS : Math.min(leftMs, FILE_AHEAD_MS);
        return inMs >= base + (long) (ahead * (1 - speed / wanted));
    }

    /** asked while it plays and while it fills: read on? */
    boolean read(long inMs, long held, boolean plays, long now) {
        if (!plays) line.silent(); else if (fillAt < 0) line.plays(now);
        long max = live ? LIVE_MAX_MS : FILE_MAX_MS;
        if (held >= maxBytes || inMs >= max) reading = false;
        else if (!reading && (live || inMs < max - TOP_UP_MS && held < maxBytes - maxBytes / 8)) reading = true;
        return reading;
    }

    /** the line brought the sound slower than it is heard, the last time it was measured: a station's other source may be lighter */
    boolean slow() { return slow; }
}
