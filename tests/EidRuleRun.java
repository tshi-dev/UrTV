package sa.urtv.home;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/** For tests/eid_rule_test.py: one question a line, one answer a line (EidRule). */
public final class EidRuleRun {
    public static void main(String[] a) throws Exception {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, "UTF-8"));
        StringBuilder out = new StringBuilder();
        for (String s; (s = in.readLine()) != null; ) {
            String[] p = s.split("\t", -1);
            switch (p[0]) {
                case "house": out.append(day(EidRule.house(l(p[1]), i(p[2]), l(p[3])))); break;
                case "now": {   // now day minute maghrib isha shift said on off
                    EidRule.Now n = EidRule.now("1".equals(p[7]), p[8], l(p[1]), i(p[2]), i(p[3]), i(p[4]), i(p[5]), l(p[6]));
                    out.append(n.what == EidRule.NONE ? "none" : n.what == EidRule.ASK ? "ask " + n.key() : (n.what == EidRule.EVE ? "eve " : "day ") + n.part() + " " + n.first);
                    break;
                }
                case "said": out.append(EidRule.said(l(p[1]), "1".equals(p[2]))); break;
                case "choices": { long[] c = EidRule.choices(l(p[1]), i(p[2])); out.append(c == null ? "null" : c[0] + " " + c[1]); break; }
                case "next": { EidRule.Now n = EidRule.next(i(p[1]), l(p[2]), i(p[3]), l(p[4])); out.append(n.first).append(' ').append(n.year); break; }
                case "offnow": out.append(EidRule.offNow(p[1], l(p[2]), i(p[3]), l(p[4]))); break;
                case "asks": out.append(EidRule.asks(i(p[1]), l(p[2]), l(p[3]))); break;
                case "greets": out.append(EidRule.greets(p[1], p[2], l(p[3]), l(p[4]))); break;
                case "dark": out.append(EidRule.dark(i(p[1]), i(p[2]), i(p[3]))); break;
                case "strip": {
                    String[] x = p[2].isEmpty() ? new String[0] : p[2].split(",");
                    double[] d = new double[x.length];
                    for (int k = 0; k < x.length; k++) d[k] = Double.parseDouble(x[k]);
                    int[] own = {0};
                    StringBuilder w = new StringBuilder();
                    for (double v : EidRule.strip(d, Double.parseDouble(p[1]), own)) w.append(' ').append(String.format(java.util.Locale.US, "%.4f", v));
                    out.append(own[0]).append(w);
                    break;
                }
                default: out.append("?");
            }
            out.append('\n');
        }
        System.out.print(out);
    }

    private static long l(String s) { return Long.parseLong(s); }
    private static int i(String s) { return Integer.parseInt(s); }
    private static String day(int[] h) { return h[0] + "-" + h[1] + "-" + h[2]; }
}
