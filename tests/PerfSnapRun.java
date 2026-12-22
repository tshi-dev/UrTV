package sa.urtv.home;

/** For tests/perf_snapshot_test.py: leaves the home many times and counts the pictures made (SnapFresh). */
public final class PerfSnapRun {
    static final long MIN = 60_000, KEEP = 10 * MIN;
    static int made;
    static void leave(SnapFresh f, String state, long at, boolean ok) { if (f.has(state, at, KEEP)) return; made++; if (ok) f.kept(state, at, f.wipes()); }
    static void say(String what) { System.out.println(what + " " + made); made = 0; }
    public static void main(String[] a) {
        SnapFresh f = new SnapFresh();
        for (int i = 0; i < 9; i++) leave(f, "glass|p1", i * MIN, true);
        say("nine-leaves-in-nine-minutes");
        leave(f, "glass|p1", 10 * MIN, true);
        say("ten-minutes-old");
        leave(f, "navy|p1", 10 * MIN + 1, true); leave(f, "navy|p1", 10 * MIN + 2, true);
        say("another-look-at-once");
        leave(f, "glass|p1", 10 * MIN + 3, true);
        say("the-first-look-again");
        f.forget(); leave(f, "glass|p1", 10 * MIN + 4, true);
        say("wiped");
        SnapFresh g = new SnapFresh();
        leave(g, "x", 0, false); leave(g, "x", 1, false); leave(g, "x", 2, true); leave(g, "x", 3, true);
        say("two-failures-then-one-good");
        SnapFresh h = new SnapFresh();
        int before = h.wipes(); h.forget();
        System.out.println("written-after-a-wipe " + (h.kept("x", 5, before) || h.has("x", 6, KEEP) ? 1 : 0));
    }
}
