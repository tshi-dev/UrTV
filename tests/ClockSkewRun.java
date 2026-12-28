package sa.urtv.screensaver;

/** For tests/clock_skew_test.py: each argument «tvMs|Date header» printed as «parsed judge», one per line. */
public final class ClockSkewRun {
    public static void main(String[] args) {
        for (String a : args) {
            if (a.startsWith("now|")) {   // 4.5: now|tvMs|net|upThen|up
                String[] f = a.split("\\|");
                System.out.println(ClockSkew.now(Long.parseLong(f[1]), Long.parseLong(f[2]), Long.parseLong(f[3]), Long.parseLong(f[4])));
                continue;
            }
            int bar = a.indexOf('|');
            long tv = Long.parseLong(a.substring(0, bar)), net = ClockSkew.parse(a.substring(bar + 1));
            System.out.println(net + " " + ClockSkew.judge(tv, net));
        }
    }
}
