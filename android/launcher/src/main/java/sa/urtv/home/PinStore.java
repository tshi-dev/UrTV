package sa.urtv.home;

/**
 * The master PIN and its wrong tries, over any small key-value store (Parental gives it the SharedPreferences; the test a map). Only the
 * PBKDF2 record is kept (PinCrypto). Five wrong tries in a row lock it for 1 minute, the next five for 5, the next five and every five
 * after for 15; a right PIN starts over. While it is locked a try is turned away without being looked at, so guessing during the wait
 * learns nothing. No Android in here.
 *
 * <p>R-787: {@code now} is the time since the TV was started (elapsedRealtime), never its clock: whoever holds the remote can move that one, and the
 * wait was over at once. That time begins at 0 with each start, so a wait from an earlier start ({@link Backing#start}) counts from the
 * beginning of this one: a restart never ends it early and never makes it longer than it was. R-795: a wait that is over is written down as
 * over ({@link #settle}), so the next start of the TV does not begin it again.
 */
public final class PinStore {
    public interface Backing {
        String get(String key);
        void put(String key, String value);
        void remove(String key);
        /** which start of the TV this is (Android's BOOT_COUNT); "" when it is not known. Asked only when there is a wrong try */
        default String start() { return ""; }
    }

    public static final int TRIES = 5;
    static final long[] WAIT_MS = {60_000L, 5 * 60_000L, 15 * 60_000L};
    private static final String RECORD = "pin", LOCK = "pinlock";   // LOCK is "wrong tries in a row,when the last one was,in which start of the TV" in one value, and ",done" once its wait is over
    private static final String DONE = "done";

    public static final int OK = 0, WRONG = 1, LOCKED = 2, NOT_SET = 3;

    /** kind: one of the four above; waitMs: how long until the next try (LOCKED, or WRONG on the try that locked it); triesLeft: before the lock (WRONG) */
    public static final class Result {
        public final int kind;
        public final long waitMs;
        public final int triesLeft;
        Result(int kind, long waitMs, int triesLeft) { this.kind = kind; this.waitMs = waitMs; this.triesLeft = triesLeft; }
    }

    private final Backing store;

    public PinStore(Backing store) { this.store = store; }

    public synchronized boolean isSet() { return store.get(RECORD) != null; }

    /** A new PIN; the tries start over. */
    public synchronized void set(String pin) {
        String record = PinCrypto.create(pin);
        store.put(RECORD, record);
        store.remove(LOCK);
    }

    /** No PIN, no tries. */
    public synchronized void clear() {
        store.remove(RECORD);
        store.remove(LOCK);
    }

    /** How long until a PIN is looked at again, 0 when it is now. */
    public synchronized long waitLeft(long now) {
        String[] p = lock();
        long wait = waitFor(fails());
        if (wait == 0 || over(p)) return 0;
        boolean thisStart = p.length > 2 && p[2].equals(store.start()) && number(p[1]) <= now;   // two parts: an older version's, by the TV's clock: as from an earlier start
        return Math.max(0, wait - (thisStart ? now - number(p[1]) : now));
    }

    /** R-795: the wait of the wrong tries so far is over: written down once, so another start of the TV does not count it again. Writes to the disk */
    public synchronized void settle(long now) {
        String[] p = lock();
        if (waitFor(fails()) == 0 || over(p) || waitLeft(now) > 0) return;
        store.put(LOCK, p[0] + "," + (p.length > 1 ? p[1] : "0") + "," + (p.length > 2 ? p[2] : "") + "," + DONE);
    }

    private static boolean over(String[] p) { return p.length > 3 && DONE.equals(p[3]); }

    /** Wrong tries in a row so far. */
    public synchronized int fails() { return (int) Math.min(number(lock()[0]), Integer.MAX_VALUE - 1); }

    public synchronized Result verify(String pin, long now) {
        String record = store.get(RECORD);
        if (record == null) return new Result(NOT_SET, 0, 0);
        long wait = waitLeft(now);
        if (wait > 0) return new Result(LOCKED, wait, 0);
        return outcome(PinCrypto.verify(pin, record), now);
    }

    /**
     * The keypad's look at the first four digits when a longer code may follow (PinRecovery): the four digits are a try, counted here and
     * now as verify would, whatever the keypad does next (submitted, abandoned with Back, the dialog dismissed, the answer coming back too
     * late), so a look is never a free try. The charge it returns lets {@link PinGate} settle the entry once: four digits submitted are
     * this try; a recovery code or a longer entry is {@link #refund}ed first (the recovery code counts nothing, a longer entry is its own try).
     */
    public synchronized Charge charge(String four, long now) {
        String before = store.get(LOCK);
        Result r = verify(four, now);
        boolean counted = r.kind == OK || r.kind == WRONG;
        return new Charge(four, r, before, store.get(LOCK), counted);
    }

    /** Undoes a {@link #charge}, only when nothing was counted since (else the charge stands). */
    public synchronized void refund(Charge c) {
        if (c == null || !c.counted || c.refunded || !java.util.Objects.equals(store.get(LOCK), c.after)) return;
        c.refunded = true;
        if (c.before == null) store.remove(LOCK); else store.put(LOCK, c.before);
    }

    /** One four-digit look, already counted. */
    public static final class Charge {
        public final String four;
        public final Result result;
        final String before, after;
        final boolean counted;
        boolean refunded;
        Charge(String four, Result result, String before, String after, boolean counted) {
            this.four = four; this.result = result; this.before = before; this.after = after; this.counted = counted;
        }
        public boolean right() { return result.kind == OK; }
    }

    private Result outcome(boolean right, long now) {
        if (right) {
            store.remove(LOCK);
            return new Result(OK, 0, TRIES);
        }
        int fails = fails() + 1;
        long lock = waitFor(fails);
        store.put(LOCK, fails + "," + now + "," + store.start());
        return new Result(WRONG, lock, lock > 0 ? 0 : TRIES - fails % TRIES);
    }

    /** The wait the nth wrong try in a row brings: none until the 5th, then 1, 5 and 15 minutes, 15 from then on. */
    static long waitFor(int fails) {
        if (fails <= 0 || fails % TRIES != 0) return 0;
        return WAIT_MS[Math.min(fails / TRIES, WAIT_MS.length) - 1];
    }

    private String[] lock() {
        String s = store.get(LOCK);
        return s == null ? new String[] {"0"} : s.split(",", -1);
    }

    /** a kept number; anything else is 0 */
    private static long number(String s) {
        try { return Math.max(0, Long.parseLong(s)); } catch (NumberFormatException e) { return 0; }
    }
}
