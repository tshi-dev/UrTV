package sa.urtv.home.setup;

/** tests/saver_keep_test.py: SaverKeepRule (4.4 R-475, the screensaver keeper) on a plain JVM. One line per case: «ok …» or «BAD …». */
public class SaverKeepRun {
    static int bad;
    static void check(String n, boolean ok) { System.out.println((ok ? "ok " : "BAD ") + n); if (!ok) bad++; }
    static int d(boolean owned, String comps, String def, boolean live, boolean offLive, boolean canWrite, boolean restored, boolean told) {
        return SaverKeepRule.decide(owned, comps, def, live, offLive, canWrite, restored, told, false);
    }

    public static void main(String[] a) {
        String O = SaverKeepRule.OURS, SYS = "com.google.android.backdrop/.Backdrop", OTHER = "com.android.dreams.basic/.Colors";
        check("owned and reset by the TV (emptied, live or at a boot): restored", d(true, null, O, true, false, true, false, false) == SaverKeepRule.RESTORE
            && d(true, "null", null, false, false, true, false, false) == SaverKeepRule.RESTORE && d(true, "", O, false, false, true, false, false) == SaverKeepRule.RESTORE);
        check("owned and found back at the system's default at a boot or a start: restored", d(true, SYS, SYS, false, false, true, false, false) == SaverKeepRule.RESTORE);
        check("not owned: untouched, whatever the TV says", d(false, null, null, false, false, true, false, false) == SaverKeepRule.NONE
            && d(false, OTHER, SYS, true, true, true, false, false) == SaverKeepRule.NONE);
        check("ours already: nothing", d(true, O, O, true, false, true, false, false) == SaverKeepRule.NONE);
        check("the person changed it: another screensaver chosen while the TV ran (even the default), or one found that is not the default: the flag is cleared",
            d(true, SYS, SYS, true, false, true, false, false) == SaverKeepRule.RELEASE && d(true, OTHER, SYS, false, false, true, false, false) == SaverKeepRule.RELEASE
            && d(true, OTHER, SYS, true, false, true, false, false) == SaverKeepRule.RELEASE);
        check("the person turned the screensaver off while the TV ran: the flag is cleared", d(true, O, O, true, true, true, false, false) == SaverKeepRule.RELEASE);
        check("no permission: the notice instead of a write, said once for that value", d(true, null, O, false, false, false, false, false) == SaverKeepRule.NUDGE
            && d(true, null, O, false, false, false, false, true) == SaverKeepRule.NONE);
        check("no loop: reset again after our one rewrite in this run: the notice, never a second write", d(true, null, O, true, false, true, true, false) == SaverKeepRule.NUDGE
            && d(true, null, O, true, false, true, true, true) == SaverKeepRule.NONE);
        check("a setup runs: nothing (it owns the screensaver then)", SaverKeepRule.decide(true, null, O, true, false, true, false, false, true) == SaverKeepRule.NONE);
        System.exit(bad == 0 ? 0 : 1);
    }
}
