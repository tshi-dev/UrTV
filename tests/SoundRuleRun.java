package sa.urtv.home;

/** For tests/sound_rule_test.py (#81): one line per case, «ok …» or «BAD …». */
public final class SoundRuleRun {
    static int bad;
    static void check(String n, boolean ok) { System.out.println((ok ? "ok " : "BAD ") + n); if (!ok) bad++; }

    /** a person's visits to the page: {how long it was open, how long after the last return}; true: marked as crashed at the last one */
    static boolean after(boolean crashes, long[]... visits) {
        int quick = 0;
        boolean broken = false;
        for (long[] v : visits) { quick = SoundRule.quick(crashes, v[0], quick, v[1]); broken = SoundRule.broken(crashes, v[0], quick); }
        return broken;
    }
    static long[] v(long away, long since) { return new long[] {away, since}; }

    public static void main(String[] a) {
        final long never = 1_700_000_000_000L, week = 7 * 86_400_000L;
        check("only a TCL on Android 11 is known to crash", SoundRule.crashes("TCL", 30) && SoundRule.crashes(" tcl ", 30) && !SoundRule.crashes("TCL", 34) && !SoundRule.crashes("Sony", 30) && !SoundRule.crashes(null, 30));
        check("known to crash: one return within 3.5 s is enough", after(true, v(3499, never)) && !after(true, v(3500, never)));
        check("known to crash: the second return within 10 s, with its «keeps stopping» window", after(true, v(6000, never), v(9999, week)) && !after(true, v(6000, never), v(10_000, 5000)));
        check("any other TV: opened by mistake and left at once is not a crash", !after(false, v(800, never)) && !after(false, v(3499, never)));
        check("any other TV: a second quick return weeks later is not either", !after(false, v(800, never), v(900, week)) && !after(false, v(800, never), v(900, SoundRule.AGAIN_MS)));
        check("any other TV: two short looks (under 10 s) are not a crash", !after(false, v(6000, never), v(6000, 8000)));
        check("any other TV: a longer look between two quick returns starts again", !after(false, v(800, never), v(20_000, 25_000), v(800, 5000)));
        check("any other TV: two quick returns one right after the other are the crash", after(false, v(800, never), v(900, 5000)));
        check("TCL's own sound panel: a TCL from Android 14 on, never the one that crashes, nor another maker", SoundRule.tclPanel("TCL", 34) && SoundRule.tclPanel("tcl", 35) && !SoundRule.tclPanel("TCL", 30) && !SoundRule.tclPanel("Sony", 34) && !SoundRule.tclPanel(null, 34));
        check("a clock that moved back is never a crash", !after(true, v(-1, never)) && !after(false, v(800, never), v(900, -5)));
        String now = SoundRule.stamp(763, "TCL/x:14/A/1"), app = SoundRule.stamp(764, "TCL/x:14/A/1"), tv = SoundRule.stamp(763, "TCL/x:14/A/2");
        check("the mark stands on the build it was made on", SoundRule.stands(true, now, SoundRule.stamp(763, "TCL/x:14/A/1")) && !SoundRule.stands(false, now, now));
        check("an update of the app or of the TV forgets it, and so does one with no stamp (4.3.x)", !SoundRule.stands(true, now, app) && !SoundRule.stands(true, now, tv) && !SoundRule.stands(true, null, now));
        check("the stamp never holds the TV's name", !now.contains("TCL") && now.matches("763\\.[0-9a-f]{8}") && SoundRule.stamp(1, null).matches("1\\.[0-9a-f]{8}"));
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
    }
}
