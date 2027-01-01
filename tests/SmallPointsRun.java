package sa.urtv.screensaver;

/** For tests/small_points45_test.py (R-1768, R-1769): the next match's kept line and the day of the last check, without a TV */
public final class SmallPointsRun {
    static int failed;
    static void check(String name, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + name); if (!ok) failed++; }
    static NextMatch.Ev at(long t) { return new NextMatch.Ev("A", "B", "1", "2", t); }

    public static void main(String[] a) {
        check("R-1768: «no match» is an answer; a cut one, a page of a hotel's network and an empty one are not", NextMatch.answers("{\"events\":null}") && NextMatch.answers("{\"events\":[]}")
            && !NextMatch.answers("{\"events\":[{\"idEvent\":") && !NextMatch.answers("<html>sign in</html>") && !NextMatch.answers("") && !NextMatch.answers("{\"message\":\"busy\"}"));
        check("R-1768: a broken answer keeps the match that is kept", NextMatch.keep(true, null, 500, 100) && NextMatch.keep(true, null, 0, 100) && NextMatch.keep(true, at(900), 500, 100));
        check("... a whole one never does, nor when another team's match is earlier or the kept one began", !NextMatch.keep(false, null, 500, 100) && !NextMatch.keep(true, at(300), 500, 100) && !NextMatch.keep(true, at(900), 50, 100));
        long h = 3600_000L;
        check("R-1769: a check is due after 6 hours, and at once when the clock went back", Updater.due(0, 7 * h) && !Updater.due(10 * h, 15 * h) && Updater.due(10 * h, 16 * h) && Updater.due(9000 * h, 10 * h));
        System.exit(failed == 0 ? 0 : 1);
    }
}
