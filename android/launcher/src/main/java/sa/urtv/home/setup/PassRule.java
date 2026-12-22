package sa.urtv.home.setup;

/** 4.4: what a press of Home that reached our home does (HomeDoor asks it before anything is drawn). No Android in here: tests/HomeTrustRun.java. */
final class PassRule {
    private PassRule() { }

    static final int SHOW = 0, PASS = 1, PAGE = 2, HELD = 3;
    /** the TV's own home did not stay: this many passes in a row, each within {@link #SOON_MS} of the last (kept on disk), then the plain page */
    static final int TRIES = 2;
    static final long SOON_MS = 3_000;

    /**
     * SHOW: our home, as always. PASS: the TV's own home is opened at once, nothing of ours is drawn. PAGE: the plain page (no home of the TV, or it did not stay). HELD: the
     * plain page after three short starts (ShortStarts).
     * @param homePress started as HOME (not from our tile, the setup or a notification)   @param stock the TV has a home of its own that is on
     */
    static int decide(boolean homePress, HomeTrust t, boolean held, boolean stock, int tries) {
        if (!homePress) return SHOW;
        if (t.mayTake() && held) return HELD;
        if (t.mayAnswer()) return SHOW;
        if (!stock) return t.state == HomeTrust.State.FAILED ? PAGE : SHOW;   // ours is the only home: it stays usable
        return tries >= TRIES ? PAGE : PASS;
    }

    /** the file's "count time": how many passes in a row before this one */
    static int tries(String text, long now) {
        try { String[] p = text.trim().split(" "); long at = Long.parseLong(p[1]); return now >= at && now - at <= SOON_MS ? Integer.parseInt(p[0]) : 0; } catch (RuntimeException e) { return 0; }
    }

    static String after(int tries, long now) { return (tries + 1) + " " + now + "\n"; }
}
