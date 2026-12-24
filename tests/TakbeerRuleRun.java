package sa.urtv.home;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/** For tests/takbeer_rule_test.py: one question a line (month, day, eve, minute of the day, Friday, the five prayers in minutes), one answer a line (TakbeerRule.due). */
public final class TakbeerRuleRun {
    private static final int[] IQAMA = {25, 20, 20, 10, 20};   // AdhanBarText.IQAMA; the test compares it with the page's

    public static void main(String[] a) throws Exception {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, "UTF-8"));
        StringBuilder out = new StringBuilder();
        for (String s; (s = in.readLine()) != null; ) {
            String[] p = s.split("\t", -1);
            long midnight = 1_800_000_000_000L, now = midnight + i(p[3]) * 60_000L;
            long[] at = new long[6];
            for (int k = 0; k < 5; k++) at[k] = midnight + i(p[5 + k]) * 60_000L;
            at[5] = now < at[0] ? at[4] - 86_400_000L : 0;   // DayParts.ishaBefore: until today's dawn only
            out.append(TakbeerRule.near(i(p[0]), i(p[1])) ? TakbeerRule.due(now, at, IQAMA, "1".equals(p[4]), i(p[0]), i(p[1]), "1".equals(p[2])) : -1).append('\n');
        }
        System.out.print(out);
    }

    private static int i(String s) { return Integer.parseInt(s); }
}
