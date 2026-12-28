package sa.urtv.home;

/**
 * 4.4 «يفتح على طول»: when the TV starts or wakes on our home, the one app or source the person chose opens by itself, after a box of five seconds that any button stops. Every rule of
 * it, with no Android in it (tests/StartRuleRun.java runs it): what a new wake is, whether the home that comes to the front belongs to it, what makes it wait and what ends it. All
 * times are the time since the TV started (elapsedRealtime: it goes on while the TV sleeps and nobody can set it). StartApp is the Android side, StartHome the box.
 */
final class StartRule {
    private StartRule() { }

    /** a standby shorter than this is not a new wake: a wrong press, or a TV that goes dark for a moment by itself */
    static final long SLEPT = 2 * 60_000L;
    /** a dark moment this soon after the TV came on is still the same waking up */
    static final long BLINK = 10_000L;
    /** the home's process that starts within this of the TV's start, the first one of it, starts with the TV */
    static final long BOOT = 3 * 60_000L;
    /** how long after the wake our home may come to the front and still be its first screen: after a start (a weak TV is slow, and some show their own home first); when it was the screen that
     *  slept; and when another one did (the TV goes home by itself at once, a person needs longer) */
    static final long BOOT_FRONT = 90_000L, HERE_FRONT = 30_000L, AWAY_FRONT = 5_000L;
    /** a press this soon is the one that woke the TV */
    static final long WOKE_KEY = 2_000L;
    /** at a start of the TV Android asks for the home twice: a second ask this soon is no press (Android 10 and newer mark a real one) */
    static final long TWICE = 15_000L;

    /** the box: not before the home has been seen, five seconds; the internet is waited for this long, a source or an app that is not there yet too; a device that is off is told about this long */
    static final long FIRST = 2_000L, RUN = 5_000L, NET = 20_000L, OFF = 60_000L;
    /** what goes first (the adhan, a page, a question) may take this long; after it nobody expects anything to open */
    static final long HOLD = 10 * 60_000L;

    /** what look() says: nothing more to do; wait, no box; the box waits for the internet; the time runs; the device is off; open it now; the app is no longer on the TV */
    static final int NO = 0, WAIT = 1, NET_WAIT = 2, RUNS = 3, SLEEPS = 4, OPEN = 5, GONE = 6;
    /** the chosen one: here, not there for now (a source the TV has not listed yet, an app on a stick), gone for good; not looked at yet */
    static final int THERE = 0, AWAY = 1, LOST = 2, UNKNOWN = 3;

    /** one waking up of the TV */
    static final class Wake {
        final boolean boot;
        final long at;
        /** our home was the screen that slept */
        boolean here;
        boolean arrived, spent;
        long ran = -1, net = -1, away = -1, off = -1;
        Wake(boolean boot, boolean here, long at) { this.boot = boot; this.here = here; this.at = at; }
        /** how much of the five seconds is gone, 0 to 1 */
        float gone(long now) { return ran < 0 ? 0f : Math.max(0f, Math.min(1f, (now - ran) / (float) RUN)); }
    }

    /** what stands now */
    static final class Now {
        /** kids mode, the watching time over, guests, the light or safe start, a start that failed, a setup that runs or was not finished */
        boolean never;
        /** a page, a question, a card or an arranging over the home, or the home is not drawn yet */
        boolean busy;
        /** the adhan or a dua plays, the adhan is a minute away, or the prayer is not called to stand yet */
        boolean prayer;
        /** THERE, AWAY, LOST or UNKNOWN */
        int there = UNKNOWN;
        /** a source: it needs no internet; its device says it sleeps (a TV that says nothing is not one) */
        boolean source, asleep;
        /** an app that uses the internet, and whether there is any */
        boolean needsNet, online;
    }

    /** the screen went off at {@code now}: when this sleep began. A dark moment right after the TV came on goes on with the sleep before it */
    static long slept(Wake w, long before, long now) { return w != null && !w.boot && !w.spent && before >= 0 && now - w.at < BLINK ? before : now; }

    /**
     * the TV started ({@code known}: an earlier process of ours lived in this start already, so this one was only started again). {@code cuts}: the power was just cut on a home that got no
     * key: the remote may be dead there, so the home stays and says how the TV's own one comes back (HomeState.cutsLeft). Any key in it and the next start opens again
     */
    static Wake started(boolean known, boolean cuts, long now) { return known || cuts || now > BOOT ? null : new Wake(true, false, now); }

    /** the screen came on; {@code off}: when it went off (-1: nobody heard it) */
    static Wake woke(long off, boolean here, long now) { return off < 0 || off > now || now - off < SLEPT ? null : new Wake(false, here, now); }

    /**
     * A person brought our home, not the TV. {@code home}: it was asked for as the home (our own tile and our pages ask another way); {@code marked}: Android says the Home button did;
     * {@code ours}: we brought it ourselves after the start (BootHome); {@code front}: it was in front already; {@code box}: with the box up, and a press is for the box, however early
     */
    static boolean person(Wake w, boolean home, boolean marked, boolean ours, boolean front, boolean box, long now) {
        if (!home) return true;
        if (ours) return false;
        if (marked) return true;
        return front && (box || !(w != null && w.boot && now - w.at < TWICE));
    }

    /** our home came to the front */
    static void front(Wake w, boolean person, long now) {
        if (w == null || w.spent || w.arrived) return;
        long d = now - w.at;
        if (d <= WOKE_KEY || !person && d <= (w.boot ? BOOT_FRONT : w.here ? HERE_FRONT : AWAY_FRONT)) w.arrived = true;
        else w.spent = true;
    }

    /** the wake is still open: what else would come over the home by itself waits for it */
    static boolean waits(Wake w) { return w != null && !w.spent && w.arrived; }

    /** something else came in front of it: only the TV itself may still bring it back for this wake */
    static void left(Wake w) {
        if (w == null || w.spent) return;
        w.arrived = w.here = false;
        w.ran = -1;
    }

    /** a button, a touch: the home is theirs for this wake. True: the box was up, and the press was for the box alone */
    static boolean pressed(Wake w, boolean box, long now) {
        if (w == null || w.spent || !box && now - w.at < WOKE_KEY) return false;
        w.spent = true;
        return box;
    }

    static int look(Wake w, Now n, long now) {
        if (w == null || w.spent || !w.arrived) return NO;
        if (n.never || now - w.at > HOLD) return end(w, NO);
        if (now - w.at < FIRST || n.busy || n.prayer || n.there == UNKNOWN) { w.ran = -1; return WAIT; }
        if (n.there != THERE) {   // an app that is being updated, or on a stick that is not read yet, is gone for a moment only
            if (w.away < 0) w.away = now;
            w.ran = -1;
            return now - w.away < NET ? WAIT : end(w, n.there == LOST ? GONE : NO);
        }
        if (n.source && n.asleep) {
            if (w.off < 0) w.off = now;
            w.ran = -1;
            return now - w.off < OFF ? SLEEPS : end(w, NO);
        }
        if (w.ran < 0) {
            if (!n.source && n.needsNet && !n.online) {
                if (w.net < 0) w.net = now;
                if (now - w.net < NET) return NET_WAIT;   // after it the app itself says what it has to say
            }
            w.ran = now;
        }
        return now - w.ran < RUN ? RUNS : end(w, OPEN);
    }

    private static int end(Wake w, int what) { w.spent = true; return what; }
}
