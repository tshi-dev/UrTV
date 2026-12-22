package sa.urtv.home;

/**
 * 4.4, the remote's safety: a press whose DOWN we took is ours until its UP, whatever ends in between (the home's yes, the filter's switch): Android's other screens never saw its start, so
 * an UP let through would do nothing, and the button would be lost. No Android in here: tests/TrustLeaseRun.java.
 */
final class HeldKey {
    /** an UP that never comes (a remote that died) holds nothing longer than this */
    static final long LONGEST_MS = 10_000;

    private int key = -1;
    private boolean home;
    private long since;

    /** this event goes on with the press we took ({@code first}: a new DOWN, which is judged afresh) */
    boolean ours(int code, boolean first, long now) {
        if (first && code == key) key = -1;
        return code == key && now - since < LONGEST_MS;
    }

    boolean home() { return home; }

    /** what became of a DOWN: {@code took}: we kept it; {@code asHome}: as the Home key */
    void down(int code, boolean took, boolean asHome, long now) { if (took) { key = code; home = asHome; since = now; } }

    /** true: the press is over */
    boolean up(int code) { if (code != key) return false; key = -1; return true; }

    boolean held(long now) { return key != -1 && now - since < LONGEST_MS; }
}
