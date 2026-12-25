package sa.urtv.screensaver;

/**
 * 4.4 the safety net of the screensaver: when the plain clock (PlainClock) stands in for our page, when the page is thrown away and made again, and how a dream
 * starts after starts that never got to a picture. The page «lives» while its clock ticks (SaverNet.ALIVE asks it). Main thread only, no Android in it
 * (tests/SaverNetRun.java).
 */
final class SaverNetRule {
    /** how often the page is asked, and how long it has to answer; one that has not painted by LATE_MS (seen at the third look, 16 s after the start) gets the plain clock over it; one silent for GONE_MS is thrown away */
    static final long LOOK_MS = 5_000, ANSWER_MS = 1_000, LATE_MS = 14_000, GONE_MS = 60_000;
    /** looks in a row that the main thread did not take: it is stuck (20 s, MainWatch) */
    static final int STUCK = 3;

    static final int NOTHING = 0, COVER = 1, UNCOVER = 2, AGAIN = 3;

    private long since;              // the page's start, or the last time it was seen alive
    private boolean lived, covered, only;

    /** a page is on its way: the dream's start, a changed setting, a dead renderer (a plain clock that is on stays until this page lives) */
    void begins(long now) { since = now; lived = false; }
    /** the page answered and its clock ticks */
    void alive(long now) { since = now; lived = true; }
    boolean lived() { return lived; }
    boolean covered() { return covered; }
    /** the page's view could not be made: the plain clock at once, the next try with AGAIN */
    void cover() { covered = true; }
    /** no more pages for this dream */
    void only() { only = true; covered = true; }

    int look(long now) {
        if (only) return NOTHING;
        long quiet = now - since;
        if (quiet >= GONE_MS) { covered = true; since = now; return AGAIN; }
        if (lived) { if (!covered) return NOTHING; covered = false; return UNCOVER; }
        if (covered || quiet < LATE_MS) return NOTHING;
        covered = true;
        return COVER;
    }

    // ---- the starts that never got to a picture (kept over a crash: SaverNet.opened)

    static final int PAGE = 0, PLAIN = 1, END = 2;
    /** two in a row: the plain clock alone, with no page; two of those too: the dream ends at once, and the TV shows its own home. After REST_MS the page has one try again. */
    static final int PLAIN_AFTER = 2, END_AFTER = 4;
    static final long REST_MS = 6 * 3600_000L;

    /** failed: the starts in a row; age: ms since the last one that tried the page (a clock that jumped, back or ahead, only means one try) */
    static int start(int failed, long age) {
        if (failed < PLAIN_AFTER || age < 0 || age >= REST_MS) return PAGE;
        return failed < END_AFTER ? PLAIN : END;
    }

    /** where the plain clock's words stand in this minute, in hundredths of the screen: another place every minute, never far */
    static int[] shift(long minute) { return SHIFT[(int) Math.abs(minute % SHIFT.length)]; }
    private static final int[][] SHIFT = {{0, 0}, {3, 4}, {-3, 6}, {-5, 1}, {4, -3}, {-2, -6}, {5, 2}, {-4, -3}};
}
