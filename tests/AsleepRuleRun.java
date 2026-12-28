package sa.urtv.home;

/** tests/asleep_test.py runs this: one line per case, «name<TAB>ok|bad». */
public class AsleepRuleRun {
    static void out(String name, boolean ok) { System.out.println(name + "\t" + (ok ? "ok" : "bad")); }
    static final long H = AsleepRule.HOUR, M = AsleepRule.MIN;

    static int adhan(int mode, long left, long wall, long due) { return AsleepRule.adhan(mode, left, wall, due, false, false, true); }

    public static void main(String[] a) {
        long wall = 1_798_500_000_000L, up = 5 * H;
        AsleepRule.State s = AsleepRule.parse(AsleepRule.line(AsleepRule.start(wall, up, 7, 2 * H, false)));
        out("two hours are two hours, and it ends by itself", AsleepRule.left(s, wall, up, 7) == 2 * H && AsleepRule.left(s, wall + H, up + H, 7) == H && AsleepRule.left(s, wall + 2 * H, up + 2 * H, 7) == 0);
        out("a clock moved on a day neither wakes it nor keeps it", AsleepRule.left(s, wall + 24 * H, up + H, 7) == H && AsleepRule.left(s, wall - 24 * H, up + 2 * H, 7) == 0);
        out("a power cut: it goes on until its end", AsleepRule.left(s, wall + H + 10 * M, 2 * M, 8) == 50 * M && AsleepRule.left(s, wall + 3 * H, M, 8) == 0);
        out("a power cut and a clock that is not right yet: its own length at most", AsleepRule.left(s, 1000, M, 8) == 2 * H - M && AsleepRule.left(s, 1000, 2 * H, 8) == 0);
        out("more than one power cut", AsleepRule.left(s, wall + 90 * M, 10 * M, 11) == 30 * M);
        AsleepRule.State z = AsleepRule.start(wall, up, 0, H, false);
        out("a TV that does not count its starts", AsleepRule.left(z, wall + 10 * M, up + 10 * M, 0) == 50 * M && AsleepRule.left(z, wall + 9 * H, up + 10 * M, 0) == 0);
        out("off, empty and broken lines are off", AsleepRule.left(null, wall, up, 7) == 0 && AsleepRule.parse("") == null && AsleepRule.parse(null) == null && AsleepRule.parse("1;2;3") == null && AsleepRule.parse("a;b;c;d") == null
                && AsleepRule.parse("1;2;3;-5") == null && AsleepRule.parse("1;2;3;99999999999") == null && AsleepRule.line(AsleepRule.start(wall, up, 7, 0, false)).isEmpty());
        out("never longer than the longest night", AsleepRule.start(wall, up, 7, 90 * H, false).length == 14 * H);
        out("until Fajr only when it is a night away", AsleepRule.untilFajr(wall + 6 * H, wall) == 6 * H && AsleepRule.untilFajr(wall + 20 * H, wall) == 0 && AsleepRule.untilFajr(wall + 5 * M, wall) == 0 && AsleepRule.untilFajr(0, wall) == 0 && AsleepRule.untilFajr(wall - H, wall) == 0);
        out("the adhan unasked is as it is", AsleepRule.mode("") == AsleepRule.ASIS && AsleepRule.mode(null) == AsleepRule.ASIS && AsleepRule.mode("junk") == AsleepRule.ASIS && adhan(AsleepRule.mode(""), H, wall, wall) == AsleepRule.ASIS);
        out("chosen, it holds while the house sleeps and not after", adhan(AsleepRule.CARD, H, wall, wall) == AsleepRule.CARD && adhan(AsleepRule.SOFT, H, wall, 0) == AsleepRule.SOFT && adhan(AsleepRule.CARD, 0, wall, wall) == AsleepRule.ASIS);
        out("the Fajr it sleeps until is the morning's, also from an alarm that is early", AsleepRule.adhan(AsleepRule.CARD, 3000, wall, wall + 3000, true, false, true) == AsleepRule.ASIS && AsleepRule.adhan(AsleepRule.CARD, 2 * H, wall, wall + 2 * H - 30_000, true, false, true) == AsleepRule.ASIS);
        out("R-1315: also when the times were corrected and it comes earlier than the end", AsleepRule.adhan(AsleepRule.CARD, 12 * M, wall, wall, true, true, true) == AsleepRule.ASIS && AsleepRule.adhan(AsleepRule.SOFT, 5 * H, wall, wall, true, false, true) == AsleepRule.SOFT);
        out("an hour or two are quiet to their last minute, at Fajr too", adhan(AsleepRule.CARD, 30_000, wall, wall + 20_000) == AsleepRule.CARD && AsleepRule.adhan(AsleepRule.SOFT, H, wall, wall, false, true, true) == AsleepRule.SOFT);
        out("R-1316: a prayer that shows no card is never nothing: its quiet opening", AsleepRule.adhan(AsleepRule.CARD, H, wall, wall, false, false, false) == AsleepRule.SOFT && AsleepRule.adhan(AsleepRule.ASIS, H, wall, wall, false, false, false) == AsleepRule.ASIS);
        AsleepRule.State n = AsleepRule.parse(AsleepRule.line(AsleepRule.start(wall, up, 7, 6 * H, true)));
        out("until Fajr is kept with it, over a power cut too", n != null && n.fajr && n.length == 6 * H && !s.fajr && AsleepRule.parse("1;2;3;4;x") == null);
        out("quiet is never louder than the family's own level", AsleepRule.softStep(30, 50, 100) == 12 && AsleepRule.softStep(5, 50, 100) == 5 && AsleepRule.softStep(-1, 4, 100) == 4 && AsleepRule.softStep(-1, 80, 100) == 12 && AsleepRule.softStep(0, 50, 100) == 0);
        out("quiet on a TV of few steps is still heard", AsleepRule.softStep(5, 8, 15) == 2 && AsleepRule.softStep(1, 3, 4) == 1);
    }
}
