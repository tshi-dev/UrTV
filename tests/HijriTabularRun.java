package sa.urtv.home.tilawah;

/** Runs HijriTabular on a plain JVM (tests/regressions/old_fixes_rc7_test.py): Ramadan 1447 (Umm al-Qura: 19 Feb to 19 Mar 2026) is month 9 by the tabular count too, one day early at most. */
public final class HijriTabularRun {
    static long at(int y, int mo, int d) {
        java.util.Calendar c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Riyadh"));
        c.clear(); c.set(y, mo - 1, d, 12, 0, 0);
        return c.getTimeInMillis();
    }
    public static void main(String[] a) {
        int[][] cases = {{2026, 2, 17, 8}, {2026, 2, 18, 9}, {2026, 2, 20, 9}, {2026, 3, 1, 9}, {2026, 3, 19, 9}, {2026, 3, 21, 10}, {2026, 1, 5, 7}, {2026, 12, 1, 6}};
        boolean ok = true;
        for (int[] c : cases) {
            int m = HijriTabular.month(at(c[0], c[1], c[2]), java.util.TimeZone.getTimeZone("Asia/Riyadh"));
            if (m != c[3]) { ok = false; System.out.println("BAD " + c[0] + "-" + c[1] + "-" + c[2] + " got " + m + " want " + c[3]); }
        }
        if (HijriTabular.month(0, java.util.TimeZone.getTimeZone("Not/AZone")) < 0) ok = false;
        System.out.println(ok ? "OK" : "FAIL");
    }
}
