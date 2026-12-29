package sa.urtv.home;

/**
 * The internet sign on the home, no Android in it (tests/NetSignRun.java). It asked only whether the TV is on a network that says it has internet, and a router that is on with its line cut
 * says so too: the sign was fine and nothing opened. Android's own check (VALIDATED) knows better, and it is the only word used here: nothing is asked by us, of anybody. Some makers never
 * set it, so it counts only on a TV whose Android has found the internet on a network before ({@code knows}, kept by NetGateAndroid.validates), and after a sleep it comes late, so the sign
 * says «cut» only when the network has not been validated for a good while. Once it says so it stays until Android validates the network; no network at all is said at once, as always.
 */
final class NetSign {
    /** not validated for this long before the sign says cut; and a look this late starts the counting again (nobody looked: another app was in front, or the TV slept) */
    static final long AWHILE = 2 * 60_000L, GAP = 3 * 60_000L;

    private long since = -1, looked = -1;
    private boolean cut;

    /** what the sign says at {@code now} (the time since the TV started). {@code clockSet}: on a TV that woke in 1970 Android's own check fails for the clock alone */
    boolean online(boolean network, boolean validated, boolean knows, boolean clockSet, long now) {
        if (!network || validated || !knows || !clockSet) { since = -1; cut = false; looked = now; return network; }
        if (since < 0 || now - looked > GAP) since = now;
        looked = now;
        if (now - since >= AWHILE) cut = true;
        return !cut;
    }
}
