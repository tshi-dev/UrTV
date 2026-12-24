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

    /** the TV's own home has this long to cover our empty page, and once more the same while it is still coming (a slow TV) */
    static final long COMES_MS = 10_000;
    /** it came, and Home was ours again by itself within this time: this many in a row, then the plain page */
    static final long SOON_MS = 3_000;
    static final int BACKS = 3;

    /**
     * The TV's own home came to the front and fell down again, over and over. A person who presses Home many times is never counted: Android marks the remote's press, and only on a TV
     * that was seen to mark it does an unmarked quick return count. The line kept on disk: "returns-in-a-row time marks".
     */
    static String passed(String line, boolean marked, long now) {
        long[] was = parse(line);
        boolean marks = marked || was[2] == 1, back = !marked && marks && now >= was[1] && now - was[1] <= SOON_MS;
        return (back ? was[0] + 1 : 0) + " " + now + " " + (marks ? 1 : 0) + "\n";
    }

    static boolean broken(String line) { return parse(line)[0] >= BACKS; }

    private static long[] parse(String line) {
        try { String[] p = line.trim().split(" "); return new long[] {Long.parseLong(p[0]), Long.parseLong(p[1]), Long.parseLong(p[2])}; } catch (RuntimeException e) { return new long[] {0, Long.MAX_VALUE, 0}; }
    }
}
