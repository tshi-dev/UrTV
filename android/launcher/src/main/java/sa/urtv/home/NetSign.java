package sa.urtv.home;

/**
 * The internet sign on the home, no Android in it (tests/NetSignRun.java). It asked only whether the TV is on a network that says it has internet, and a router that is on with its line cut
 * says so too: the sign was fine and nothing opened. Android's own check (VALIDATED) knows better, but some makers never set it, and after a sleep it comes late. So the sign says «cut»
 * only when the network has not been validated for a good while AND our own question (NetGateAndroid.reaches) got no answer twice, a while apart. Once it says so it stays until Android
 * validates the network or our question is answered; no network at all is said at once, as always.
 */
final class NetSign {
    /** not validated for this long before we ask at all; between two questions; between two after one that was answered; and a look this late starts the counting again (nobody looked: another app was in front, or the TV slept) */
    static final long AWHILE = 2 * 60_000L, AGAIN = 60_000L, FINE = 15 * 60_000L, GAP = 3 * 60_000L;
    static final int TIMES = 2;

    private long since = -1, looked = -1, asked = -1;
    private int failed;
    private boolean cut, works, asking;

    /** what the sign says at {@code now} (the time since the TV started) */
    boolean online(boolean network, boolean validated, long now) {
        if (!network || validated) { since = -1; asked = -1; failed = 0; cut = works = false; looked = now; return network; }
        if (since < 0 || now - looked > GAP) { since = now; if (!cut) failed = 0; }
        looked = now;
        return !cut;
    }

    /** our own question is due. {@code clockSet}: a TV that woke in 1970 trusts no certificate, so its question would always fail */
    boolean due(boolean clockSet, long now) {
        return clockSet && !asking && since >= 0 && now - since >= AWHILE && (asked < 0 || now - asked >= (works ? FINE : AGAIN));
    }

    void ask(long now) { asking = true; asked = now; }

    /** the answer; true: the sign changes */
    boolean answer(boolean yes) {
        asking = false;
        boolean was = cut;
        if (since < 0) return false;   // validated, or off the network, meanwhile
        works = yes;
        failed = yes ? 0 : failed + 1;
        cut = failed >= TIMES;
        return cut != was;
    }
}
