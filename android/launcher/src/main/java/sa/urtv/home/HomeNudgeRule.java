package sa.urtv.home;

/**
 * 4.3: a TV that got the home app by Downloader and only opened it keeps the stock home on the Home key, and nothing said so. While we are not the home the TV goes to,
 * the top of the home shows one card that opens «إعداد تلفزيوني»; «لاحقاً» hides it for 7 days, then 30, then for good. Never once we are the home, never in kids mode. No Android in here.
 */
final class HomeNudgeRule {
    private HomeNudgeRule() { }

    /** «لاحقاً» hides the card for 7 days, then for 30 after a second press, then for good (the settings' row «إعداد تلفزيوني» stays the way in) */
    static final long FIRST_MS = 7 * 24 * 3600_000L, SECOND_MS = 30 * 24 * 3600_000L, NEVER = Long.MAX_VALUE;

    /** is the card shown: we are not the Home, not kids mode, and no «لاحقاً» is still in force (a clock gone back past the end by more than the longest wait counts as over) */
    static boolean show(boolean isDefaultHome, boolean kids, long laterUntil, long now) {
        if (isDefaultHome || kids || laterUntil == NEVER) return false;
        return laterUntil <= 0 || now >= laterUntil || laterUntil - now > SECOND_MS;
    }

    /** when «لاحقاً» ends if pressed now, as the {@code presses}-th time (0 = the first): 7 days, then 30, then never */
    static long laterUntil(long now, int presses) { return presses <= 0 ? now + FIRST_MS : presses == 1 ? now + SECOND_MS : NEVER; }

    /**
     * 4.4 (R-594): somebody moves a mouse on our home, and no key came from any remote since the home opened: after this long the bar offers the TV's own home. It only offers:
     * «لاحقاً» on it is for good (a person may like the mouse).
     */
    static final long MOUSE_ONLY_MS = 20_000L;

    /** @param mouseAt when the first mouse move came (0: none)   @param keyed a key came to our home since it opened   @param refused «لاحقاً» was pressed on this offer */
    static boolean remoteDead(long mouseAt, boolean keyed, boolean refused, long now) { return mouseAt > 0 && !keyed && !refused && now - mouseAt >= MOUSE_ONLY_MS; }

    /**
     * R-1018 (the owner, 25 Dec 2026): most TVs come from 4.3.8, and one whose Home key still goes to its own home is asked once, on the same bar: open on UrTV? Nothing is switched by itself:
     * «إيه» opens «إعداد تلفزيوني», which tries the remote first and gives the TV's home back alone. «لا» is for good, and so was a third «لاحقاً» in 4.3. Unanswered, the bar comes on three visits.
     */
    static final int OFFERS = 3, REFUSED = 99;

    /** @param offered how many visits showed it, or {@link #REFUSED}   @param laterUntil the wait 4.3's «لاحقاً» left   @param untried no trial of our home was ever begun here (HomeTrust NONE) */
    static boolean offer(boolean isDefaultHome, boolean untried, int offered, long laterUntil) { return !isDefaultHome && untried && offered >= 0 && offered < OFFERS && laterUntil != NEVER; }

    /**
     * R-1366: after an update Android binds our add-on's service some minutes later by itself: «the TV did not start it» is said only when a second look, this long
     * after the first, still finds it stopped, and that look has a new answer. {@code since}: the first look that found it so (0: it runs)
     */
    static final long STUCK_MS = 120_000L, STUCK_SHOWN_MS = 5_000L, STUCK_REST_MS = 60_000L;
    static long stuckSince(long since, boolean stuck, long now) { return !stuck ? 0 : since > 0 ? since : Math.max(1, now); }
    static boolean stuckSays(long since, boolean fresh, long now) { return since > 0 && fresh && now - since >= STUCK_MS; }

    /**
     * when to look again: as soon as the two minutes are over, at once for a new answer, every few seconds while the line stands (it goes as soon as the service runs), else each minute.
     * R-1759: {@code wanted}: the line may be shown at all; after «لاحقاً», or with another line in its place, nothing stands there that has to go: each minute
     */
    static long stuckLookIn(long since, boolean fresh, boolean shown, boolean wanted, long now) {
        long left = since + STUCK_MS - now;
        return left > 0 ? left : !wanted ? STUCK_REST_MS : !fresh ? 200 : shown ? STUCK_SHOWN_MS : STUCK_REST_MS;
    }

    /** R-1591: how long a line of the bar was on the screen, in all its pieces since the home came to the front */
    static final class Read {
        private long sum, since = -1;

        void look(boolean seen, long now) {
            if (since >= 0) sum += now - since;
            since = seen ? now : -1;
        }

        /** so far, and it goes on */
        long soFar(long now) { return sum + (since >= 0 ? now - since : 0); }

        long end(long now) { look(false, now); long all = sum; sum = 0; return all; }
    }

    /** the first press */
    static long laterUntil(long now) { return laterUntil(now, 0); }
}
