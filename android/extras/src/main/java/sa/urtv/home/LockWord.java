package sa.urtv.home;

/**
 * R-731: may «no PIN is set» be kept from this answer of our home, for the time it does not answer any more? A home that died left the Settings key and the app buttons with nobody to ask,
 * and they opened that home. The question goes out only as our home's screen comes to the front: it has just closed what a PIN had opened, at any other time a no may only mean that the
 * PIN was given a moment ago. So a no is kept only when it came at once, and the home said nothing new meanwhile; a yes always counts. No Android in here: tests/LockWordRun.java.
 */
final class LockWord {
    static final long SOON_MS = 3_000;
    /** nothing learned: what is kept stays; a PIN is set; no PIN is set */
    static final int NOTHING = 0, LOCKED = 1, OPEN = 2;

    private int number;

    synchronized int ask() { return ++number; }

    /** the home says that something changed: no answer that is on its way counts */
    synchronized void changed() { number++; }

    /** {@code needsPin} null: no answer */
    synchronized int answer(int n, Boolean needsPin, long tookMs) {
        if (n != number || needsPin == null) return NOTHING;
        return needsPin ? LOCKED : tookMs <= SOON_MS ? OPEN : NOTHING;
    }
}
