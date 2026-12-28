package sa.urtv.home;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Calendar;
import java.util.TimeZone;

import sa.urtv.home.phone.QrCode;

/** tests/guests_rule_test.py and tests/guests_test.py: one line per question (its words base64, so any character may be in them), one line of answer */
public class GuestsRuleRun {
    static String un(String b) { return new String(Base64.getDecoder().decode(b), StandardCharsets.UTF_8); }
    static String b(String s) { return s == null ? "-" : Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8)); }

    static long at(TimeZone tz, String when) {   // 2026-12-24T19:30
        String[] p = when.split("[-T:]");
        Calendar c = Calendar.getInstance(tz);
        c.clear();
        c.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]), Integer.parseInt(p[3]), Integer.parseInt(p[4]));
        return c.getTimeInMillis();
    }

    public static void main(String[] a) throws Exception {
        java.io.PrintStream out = new java.io.PrintStream(System.out, true, "UTF-8");
        java.util.Scanner in = new java.util.Scanner(System.in, "UTF-8");
        while (in.hasNextLine()) {
            String[] q = in.nextLine().split("\t", -1);
            switch (q[0]) {
                case "strip": out.println(b(GuestsRule.strip(un(q[1])))); break;
                case "panels": out.println(b(GuestsRule.panels(un(q[1])))); break;
                case "closes": out.println(GuestsRule.closes(un(q[1]))); break;
                case "locks": out.println(b(String.join(",", GuestsRule.locks(un(q[1]).split(","))))); break;
                case "asks": {   // zone, since, asked, now
                    TimeZone tz = TimeZone.getTimeZone(un(q[1]));
                    out.println(GuestsRule.asks(true, at(tz, un(q[2])), "1".equals(q[3]), at(tz, un(q[4])), tz));
                    break;
                }
                case "asks0": out.println(GuestsRule.asks(!"off".equals(q[1]), "old".equals(q[1]) ? 5L : 1_700_000_000_000L, false, System.currentTimeMillis(), TimeZone.getTimeZone("Asia/Riyadh"))); break;
                case "check": out.println(WifiQr.check(un(q[1]), un(q[2]), "1".equals(q[3]))); break;
                case "typed": out.println(b(WifiQr.password(un(q[1])))); break;
                case "text": out.println(b(WifiQr.text(un(q[1]), un(q[2]), "1".equals(q[3]), "1".equals(q[4])))); break;
                case "code": {
                    QrCode c = WifiQr.code(un(q[1]), un(q[2]), "1".equals(q[3]), "1".equals(q[4]));
                    if (c == null) { out.println("-"); break; }
                    StringBuilder m = new StringBuilder(c.size + " ");
                    for (int y = 0; y < c.size; y++) for (int x = 0; x < c.size; x++) m.append(c.dark(x, y) ? '1' : '0');
                    out.println(m);
                    break;
                }
                default: out.println("?");
            }
        }
    }
}
