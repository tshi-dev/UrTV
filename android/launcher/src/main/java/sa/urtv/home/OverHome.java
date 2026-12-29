package sa.urtv.home;

/**
 * 4.5: one full page at a time over the home. Five features each have a page that covers it; this is the order in which they have the screen when more than one wants it: the
 * children's moon, the guests' screen, the iftar's countdown, the school morning, the Eid's greeting. (The crash and safe pages are screens of their own, so the home is not in front then; the adhan's bar
 * lies over all of them and has its keys first.) A page that is under another is not drawn and has no key; it comes back by itself when the one over it has gone, if its own time is still
 * there. MainActivity.settle is the one place that acts on it. The screensaver's page has the same order for its own (src/eid.js: the greeting waits for the iftar's countdown).
 * No Android in here (tests/over_home_test.py runs it).
 */
final class OverHome {
    private OverHome() { }

    /** nothing over it, then each page over the ones before it */
    static final int HOME = 0, EID = 1, SCHOOL = 2, IFTAR = 3, GUESTS = 4, MOON = 5;

    /** who is seen, of the ones that are up */
    static int top(boolean moon, boolean guests, boolean iftar, boolean school, boolean eid) { return moon ? MOON : guests ? GUESTS : iftar ? IFTAR : school ? SCHOOL : eid ? EID : HOME; }

    /** {@code page} may take the screen from {@code top}: only from one under it */
    static boolean comes(int page, int top) { return page > top; }

    /** the home under {@code top} is put to rest (no card's page runs, nothing takes the focus there); under the iftar's countdown it is only not drawn, so the person is where they were after it */
    static boolean rests(int top) { return top != HOME && top != IFTAR; }

    /** a question or a page of something else that would open by itself now: only over the home itself, or ({@code guests}) one about the guests over their own screen */
    static boolean quiet(int top, boolean guests) { return top == HOME || guests && top == GUESTS; }
}
