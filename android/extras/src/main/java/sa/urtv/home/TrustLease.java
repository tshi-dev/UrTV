package sa.urtv.home;

/**
 * 4.4, the remote's safety: our home's yes («may our home be this TV's home») is lent for a while, never given for good: it ends by itself unless it was asked again, so a lost word of a
 * rescue cannot leave the key filter, the Home watch or the catch on. Asked again well before its end, so a TV where all is fine never sees them flicker; a key asks nothing, it only
 * compares a time. Each question has a number: an answer that comes after its time, or after a newer question, is dropped. No Android in here: tests/TrustLeaseRun.java.
 */
final class TrustLease {
    /** a yes counts this long; it is asked again this long after it came; an answer has this long to come */
    static final long GOOD_MS = 6 * 60_000L, RENEW_MS = 4 * 60_000L, ANSWER_MS = 10_000;

    private int number;
    private boolean take, filter;
    private long until = Long.MIN_VALUE;

    synchronized int ask() { return ++number; }

    /** a question whose time is up: its answer counts for nothing any more. False: it was answered, or a newer one goes on */
    synchronized boolean late(int n) { if (n != number) return false; number++; return true; }

    /** false: dropped (too late). A home that said nothing changes nothing: the yes before it goes on to its own end */
    synchronized boolean answer(int n, boolean said, boolean mayTake, boolean mayFilter, long now) {
        if (n != number) return false;
        number++;
        if (said) { take = mayTake; filter = mayFilter; until = now + GOOD_MS; }
        return true;
    }

    /** the home says its state changed, or this service starts: no yes, and no answer that is on its way counts */
    synchronized void off() { number++; take = filter = false; until = Long.MIN_VALUE; }

    synchronized boolean take(long now) { return take && now < until; }
    /** R-628: the last word was a yes, and its time is over with no newer word (a long sleep: it ends on the clock that runs then, the next question waits on the one that does not) */
    synchronized boolean ranOut(long now) { return take && now >= until; }

    /** R-632: the installed home's own list of providers says that it is one from before the question: the list was read, and what is asked is not in it. Nothing readable: no */
    static boolean older(java.util.Collection<String> doors, String asked) { return doors != null && !doors.isEmpty() && !doors.contains(asked); }

    synchronized boolean filter(long now) { return filter && now < until; }
    synchronized long left(long now) { return take || filter ? Math.max(0, until - now) : 0; }
}
