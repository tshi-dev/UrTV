package sa.urtv.home.setup;

/** 4.4: what a press of Home that reached our home does (HomeDoor asks it before anything is drawn). No Android in here: tests/HomeTrustRun.java. */
final class PassRule {
    private PassRule() { }

    static final int SHOW = 0, PASS = 1, PAGE = 2, HELD = 3, ASK = 4, APPS = 5;

    /**
     * SHOW: our home, as always. PASS: the TV's own home is opened at once, nothing of ours is drawn. PAGE: the plain page (no home of the TV, or it did not come). HELD: the
     * plain page after three short starts (ShortStarts). ASK: the person picked ours by hand and its remote was never tried: the trial's page, once.
     * @param homePress started as HOME (not from our tile, the setup or a notification)   @param stock the TV has a home of its own that is on   @param broken {@link #broken}
     */
    static int decide(boolean homePress, HomeTrust t, boolean held, boolean stock, boolean broken) {
        if (!homePress) return SHOW;
        if (t.mayTake() && held) return HELD;
        if (t.mayAnswer() || "1".equals(t.get("wait"))) return SHOW;
        if (!stock) return t.state == HomeTrust.State.FAILED ? PAGE : SHOW;   // ours is the only home: it stays usable
        if ((t.state == HomeTrust.State.NONE || t.state == HomeTrust.State.SAFE) && !"1".equals(t.get("asked"))) return ASK;
        return broken ? PAGE : PASS;
    }

    /** R-716: the same while our home rests after it failed ({@code rest}, HomeRest): a press of Home goes to the TV's own home. APPS: a TV that has none, or whose own does not
     * come: the person's apps, on the page that tries ours again when its rest is over (SafeActivity) */
    static int decide(boolean homePress, boolean rest, HomeTrust t, boolean held, boolean stock, boolean broken) {
        return homePress && rest ? stock && !broken ? PASS : APPS : decide(homePress, t, held, stock, broken);
    }

    /**
     * R-1444: ... and {@code only}: the TV has no other home at all, on or off (it was removed for the user, or there never was one). Then Home shows ours whatever its remote's trial said: a page
     * that promises the TV's own home would be a TV without a home. A home of ours that keeps failing still gives way to the page with the apps.
     */
    static int decide(boolean homePress, boolean rest, HomeTrust t, boolean held, boolean stock, boolean broken, boolean only) {
        return only && !rest ? SHOW : decide(homePress, rest, t, held, stock, broken);
    }

    /** the TV's own home has this long to cover our empty page, and once more the same while it is still coming (a slow TV) */
    static final long COMES_MS = 10_000;
    /** it came, and Home was ours again by itself within this time: this many in a row, then the plain page */
    static final long SOON_MS = 3_000;
    static final int BACKS = 3;
    /** R-738: the same on a TV that was never seen to mark the remote's press: there nobody says which return was a person's */
    static final int BACKS_BLIND = 6;
    /** ... and two presses closer than this are a person's: a home that fell down has to start again first, and that takes a TV longer */
    static final long PRESS_MS = 1_000;
    /** the plain page answers Home for this long after such a round, then (or after the next start of the TV) the TV's own home gets a new chance */
    static final long BROKEN_MS = 10 * 60_000L;

    static String passed(String line, boolean marked, long now) { return passed(line, marked, now, -1); }

    /**
     * The TV's own home came to the front and fell down again, over and over. Android marks the remote's press, so on a TV that was seen to mark it a person who presses Home many times is
     * never counted, and every unmarked quick return is. On a TV that never marked one (R-738) a return counts only when all of this is so: the TV's own home really covered our page
     * since the last time ({@code came}: a press that is faster than the home, or one that finds nothing, is no return), ours was asked again within SOON_MS of that, and not
     * sooner than PRESS_MS after the last time (a key pressed again and again). While the TV's own home is Home, a press on it does not reach us at all. BACKS_BLIND of them in a row,
     * and one slower press or one quicker one in between begins again. Somebody who still does that gets a page with a way on, for BROKEN_MS at most, and its button ends it.
     * The line kept on disk: "returns-in-a-row time marks".
     * @param came when the TV's own home covered our page last (the clock of {@code now}); -1: not known
     */
    static String passed(String line, boolean marked, long now, long came) {
        long[] was = parse(line);
        boolean marks = marked || was[2] == 1, fell = came >= was[1] && now >= came && now - came <= SOON_MS;
        boolean back = !marked && now >= was[1] && (marks ? fell || now - was[1] <= SOON_MS : fell && now - was[1] >= PRESS_MS);
        return (back ? was[0] + 1 : 0) + " " + now + " " + (marks ? 1 : 0) + "\n";
    }

    static boolean broken(String line) { long[] was = parse(line); return was[0] >= (was[2] == 1 ? BACKS : BACKS_BLIND); }

    /** ... and it still counts now */
    static boolean broken(String line, long now) { return broken(line) && now >= parse(line)[1] && now - parse(line)[1] < BROKEN_MS; }

    private static long[] parse(String line) {
        try { String[] p = line.trim().split(" "); return new long[] {Long.parseLong(p[0]), Long.parseLong(p[1]), Long.parseLong(p[2])}; } catch (RuntimeException e) { return new long[] {0, Long.MAX_VALUE, 0}; }
    }
}
