package sa.urtv.home;

import java.util.HashMap;
import java.util.Map;

/**
 * 4.4, the remote's safety: a press whose DOWN we took is ours until its own UP, whatever ends in between (the home's yes, the filter's switch) and whatever other button goes down
 * meanwhile: Android's other screens never saw its start, so an UP let through would do nothing, and the button would be lost. No Android in here: tests/TrustLeaseRun.java.
 */
final class HeldKey {
    /** an UP that never comes (a remote that died) holds nothing longer than this */
    static final long LONGEST_MS = 10_000;

    private static final class Press { boolean home; long since; }
    private final Map<Integer, Press> held = new HashMap<>();

    /** this event goes on with a press we took ({@code first}: a new DOWN, which is judged afresh) */
    boolean ours(int code, boolean first, long now) {
        if (first) held.remove(code);
        held.values().removeIf(p -> now - p.since >= LONGEST_MS);
        return held.containsKey(code);
    }

    /** this press was taken as the Home key */
    boolean home(int code) { Press p = held.get(code); return p != null && p.home; }

    /** what became of a DOWN: {@code took}: we kept it; {@code asHome}: as the Home key */
    void down(int code, boolean took, boolean asHome, long now) { if (took) { Press p = new Press(); p.home = asHome; p.since = now; held.put(code, p); } }

    /** true: the press is over */
    boolean up(int code) { return held.remove(code) != null; }

    boolean held(long now) { for (Press p : held.values()) if (now - p.since < LONGEST_MS) return true; return false; }
}
