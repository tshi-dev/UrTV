package sa.urtv.home;

/**
 * R-1060 the owner, on his TV: «switching between the market, then my list takes splits of seconds». The markets page keeps every tab it has built and
 * builds the ones beside it while nobody presses, so a press only brings a tab back. This is which one is built next, and which are let go. No Android in
 * here (tests/markets_tabs_test.py).
 */
final class TabKeep {
    private TabKeep() { }

    /** the tabs a press of the arrows reaches (4.4: the currencies are one of the three words now, so they are built ahead like the others); index 1, the old list, is inside the first page and always says it is shut */
    static final int WALKED = 4;
    /** nobody pressed a key for this long: the next one may be built; and between two of them, so a key never waits for more than one */
    static final long QUIET_MS = 400, GAP_MS = 120;
    /** a kept tab comes over the one before it in this long, by alpha alone; none on a weak TV */
    static final long FADE_MS = 150;

    /** how many are kept, the shown one with them: a weak TV keeps two */
    static int room(boolean weak) { return weak ? 2 : WALKED; }

    /** the tab to build now, or -1: the one after the shown one first, then the one before it. {@code ready}: it is kept and says what it would say now; {@code closed}: it asks for the PIN first */
    static int next(int shown, boolean[] ready, boolean[] closed, boolean weak) {
        if (shown < 0) return -1;
        int have = 0;
        for (int i = 0; i < ready.length; i++) if (i != shown && ready[i]) have++;
        if (have >= room(weak) - 1) return -1;
        for (int i : new int[] {shown + 1, shown - 1, 0, 1, 2, 3}) if (i >= 0 && i < WALKED && i != shown && !ready[i] && !closed[i]) return i;
        return -1;
    }

    /** a tab that is let go as {@code shown} comes (or is built beside it): on a weak TV all but the one there was before */
    static boolean drops(int tab, int shown, int before, boolean weak) { return weak && tab != shown && tab != before; }
}
