package sa.urtv.home;

/**
 * When the home may open «ابدأ بـ» by itself (R-1142; no Android, tests/parts_test.py). The owner's rule: offered once, never nagging. Left without an answer it waits
 * 12 hours, also over a new start of the home (a weak TV ends it behind the question) and a power cut: the time it was asked is kept on disk.
 */
final class StartAsk {
    static final long AGAIN_MS = 12 * 3_600_000L;
    /** after a boot a TV without a battery has an old time until the network says the right one: that long it is waited for */
    static final long CLOCK_MS = 10 * 60_000L;
    /** a time before 2020 is a clock that was not set yet (as HomeRest has it) */
    static final long CLOCK_SET = 1_577_836_800_000L;
    static final int ASK = 0, NOT = 1, LATER = 2;

    private StartAsk() { }

    /** {@code at}: when it was last asked (0: never on this TV); {@code up}: the time since the boot. LATER: the clock is not to be trusted yet, look again at the next minute */
    static int now(long at, long now, long up) {
        if (at == 0) return ASK;
        if ((now < at || now < CLOCK_SET) && up < CLOCK_MS) return LATER;
        return Math.abs(now - at) < AGAIN_MS ? NOT : ASK;   // the difference either way: a clock that went back does not hold it for ever
    }
}
