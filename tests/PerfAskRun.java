package sa.urtv.home;

/** For tests/perf_ask_once_test.py: ten minutes of the home's tick on AskOnce, the package manager's calls counted. */
public final class PerfAskRun {
    static int asked; static long build = 1; static String search = null;
    static long code(AskOnce m, String p, long now) { return m.get(p, now, () -> { asked++; return build; }); }
    /** the tick's worst case: the pill (3 versions), the card (3), its target (3), the search */
    static String tick(AskOnce m, long now) {
        long last = 0;
        for (int i = 0; i < 3; i++) for (String p : new String[] {"home", "saver", "extras"}) last = code(m, p, now);
        return last + "/" + m.get("search", now, () -> { asked++; return search; });
    }
    static void say(String k, String saw) { System.out.println(k + "=" + asked + " " + saw); asked = 0; }
    public static void main(String[] a) {
        AskOnce m = new AskOnce();
        String saw = "";
        for (int i = 0; i < 10; i++) saw = tick(m, 60_000L * i);
        say("ten-minutes", saw);
        build = 2; search = "s"; m.forget();   // PACKAGE_REPLACED
        say("updated", tick(m, 601_000));
        build = 3;   // the signal was lost
        say("within-the-hour", tick(m, 601_000 + AskOnce.KEEP_MS - 1));
        say("after-an-hour", tick(m, 601_000 + AskOnce.KEEP_MS));
        // forgotten while the question was on its way: the answer is not kept
        final AskOnce r = new AskOnce();
        r.get("home", 0, () -> { r.forget(); asked++; return 1L; });
        say("forgotten-meanwhile", "" + r.get("home", 1, () -> { asked++; return 9L; }));
    }
}
