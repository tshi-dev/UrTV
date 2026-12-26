package sa.urtv.home;

/** StartAsk for real (tests/parts_test.py): one line a case, "name got" */
public final class StartAskRun {
    private static void say(String name, long at, long now, long up) { System.out.println(name + " " + new String[] {"ask", "not", "later"}[StartAsk.now(at, now, up)]); }

    public static void main(String[] a) {
        final long T = 1_798_000_000_000L, M = 60_000L, H = 60 * M;
        say("new", 0, T, 5 * H);
        say("newNoClock", 0, 30_000, 30_000);
        say("endedBehindIt", T, T + 5_000, 5 * H);
        say("afterCut", T, T + 2 * M, M);
        say("almost", T, T + 12 * H - 1, 5 * H);
        say("later12h", T, T + 12 * H, 5 * H);
        say("cutClockNotSetYet", T, 40_000, 40_000);
        say("cutOldClock", T, T - 90 * 24 * H, M);
        say("clockWentBackLittle", T, T - H, 5 * H);
        say("clockWentBackFar", T, T - 90 * 24 * H, 5 * H);
        say("neverHadAClock", 700_000, 900_000, 900_000);
    }
}
