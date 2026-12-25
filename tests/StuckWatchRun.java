package sa.urtv.home;

/** For tests/addon_net_test.py: StuckWatch (R-730: a frozen add-on ends itself). One "PASS|FAIL name" line per check. */
public final class StuckWatchRun {
    private static void ok(String name, boolean got) { System.out.println((got ? "PASS " : "FAIL ") + name); }

    /** how long after the main thread stopped the end comes, with ticks this far apart; -1: not in a thousand ticks */
    private static long endAfter(long tick) {
        StuckWatch w = new StuckWatch();
        w.tick(tick);
        for (int i = 1; i <= 1000; i++) if (w.tick(tick) == StuckWatch.END) return i * tick;
        return -1;
    }

    public static void main(String[] args) {
        StuckWatch w = new StuckWatch();
        boolean fine = true;
        for (int i = 0; i < 1200; i++) { fine &= w.tick(StuckWatch.TICK_MS) == StuckWatch.ASK; w.answered(); }
        ok("an hour of answers: one question a tick, never an end", fine && !w.silent());
        long end = endAfter(StuckWatch.TICK_MS);
        ok("a main thread that is silent: the end after eight seconds, not before, and not long after", end >= StuckWatch.DEAD_MS && end <= StuckWatch.DEAD_MS + StuckWatch.TICK_MS);
        ok("ticks that all come late (the whole TV is busy): never an end", endAfter(StuckWatch.TICK_MS + StuckWatch.LATE_MS + 1) == -1);
        StuckWatch m = new StuckWatch();
        m.tick(3_000);
        boolean mixed = m.tick(3_000) == StuckWatch.WAIT && m.tick(60_000) == StuckWatch.WAIT && m.tick(3_000) == StuckWatch.WAIT && m.tick(9_000) == StuckWatch.WAIT && m.tick(3_000) == StuckWatch.END;
        ok("a late tick between the others is not counted, the ones on time are", mixed);
        StuckWatch a = new StuckWatch();
        a.tick(3_000); a.tick(3_000); a.tick(3_000); a.answered();
        ok("an answer in the last moment: asked anew, counted from nothing", a.tick(3_000) == StuckWatch.ASK && a.tick(3_000) == StuckWatch.WAIT && a.tick(3_000) == StuckWatch.WAIT && a.tick(3_000) == StuckWatch.END);
        ok("an end that was not allowed is looked at again only after as long", a.silent() && a.tick(3_000) == StuckWatch.WAIT && a.tick(3_000) == StuckWatch.WAIT && a.tick(3_000) == StuckWatch.END);

        // the ends in ten minutes
        long min = 60_000;
        String k = StuckWatch.ended("", 7, 2 * min);
        ok("one end, two ends: the filter comes back", !StuckWatch.rests("", 7, 0) && !StuckWatch.rests(k, 7, 2 * min + 5) && !StuckWatch.rests(k = StuckWatch.ended(k, 7, 5 * min), 7, 5 * min + 5));
        k = StuckWatch.ended(k, 7, 11 * min);
        ok("the third in ten minutes: no filter, also hours later in the same start of the TV", StuckWatch.rests(k, 7, 11 * min + 5) && StuckWatch.rests(k, 7, 900 * min));
        ok("the TV started again: the filter is back, and the ends are counted from nothing", !StuckWatch.rests(k, 8, 1 * min) && !StuckWatch.rests(k, 8, 900 * min) && !StuckWatch.rests(StuckWatch.ended(k, 8, 12 * min), 8, 12 * min));
        ok("a TV that does not count its starts: a time still to come is from another one", StuckWatch.rests(StuckWatch.ended(StuckWatch.ended(StuckWatch.ended("", -1, 50 * min), -1, 51 * min), -1, 52 * min), -1, 53 * min)
            && !StuckWatch.rests(StuckWatch.ended(StuckWatch.ended(StuckWatch.ended("", -1, 50 * min), -1, 51 * min), -1, 52 * min), -1, 1 * min));
        String slow = "";
        boolean never = true;
        for (long t = min; t < 2_000 * min; t += 5 * min + 1) { slow = StuckWatch.ended(slow, 7, t); never &= !StuckWatch.rests(slow, 7, t); }
        ok("ends far apart never add up, and the line stays short", never && slow.length() < 60);
        ok("a line nobody can read is no line", !StuckWatch.rests("what is this", 7, min) && !StuckWatch.rests(null, 7, min) && !StuckWatch.rests("7 1 2 x", 7, min) && StuckWatch.ended("7 1 2 x", 7, min).equals("7 " + min));

        // an add-on that freezes every time its filter comes on
        String line = "";
        long now = 3 * min;
        int ends = 0;
        for (int start = 0; start < 50 && !StuckWatch.rests(line, 7, now); start++) { now += 20_000; line = StuckWatch.ended(line, 7, now); ends++; }
        ok("an add-on that freezes at every start ends three times, then rests", ends == StuckWatch.MAX_ENDS);
        ok("an end that could not be written down: only after a whole window of life", StuckWatch.mayEnd(true, 0) && !StuckWatch.mayEnd(false, StuckWatch.WINDOW_MS - 1) && StuckWatch.mayEnd(false, StuckWatch.WINDOW_MS));

        StackTraceElement[] at = new StackTraceElement[30];
        for (int i = 0; i < at.length; i++) at[i] = new StackTraceElement("sa.urtv.home.C" + i, "m", "Secret.java", 77);
        String log = StuckWatch.line(at);
        ok("the log names classes and methods only, and not without end", log.startsWith("main thread stuck at sa.urtv.home.C0.m < sa.urtv.home.C1.m < ") && !log.contains("Secret") && !log.contains("77") && log.endsWith("C11.m")
            && StuckWatch.line(new StackTraceElement[0]).equals("main thread stuck"));
    }
}
