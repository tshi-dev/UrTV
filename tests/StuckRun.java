package sa.urtv.home;

/** tests/safety_net_test.py: each argument is one tick of StuckRule: letters y/n (the page answered), d (it never drew), x (a start failed before), s (the setup runs), L (the tick came late), R (another page came); «n*12» repeats. Prints the first verdict that is not «fine» and its tick */
public final class StuckRun {
    public static void main(String[] args) {
        StuckRule r = new StuckRule();
        int at = 0;
        long now = 1_000_000;
        for (String a : args) {
            String[] p = a.split("\\*");
            for (int i = 0; i < (p.length > 1 ? Integer.parseInt(p[1]) : 1); i++) {
                if (p[0].contains("R")) { r.reset(); continue; }
                at++;
                long took = StuckRule.TICK_MS + (p[0].contains("L") ? StuckRule.LATE_MS + 1 : 5);
                now += took;
                int v = r.tick(p[0].contains("y"), !p[0].contains("d"), p[0].contains("x"), p[0].contains("s"), took, now);
                if (v != StuckRule.FINE) { System.out.println((v == StuckRule.STUCK ? "stuck " : "noframe ") + at + (v == StuckRule.STUCK ? " " + (now - r.since()) / 1000 : "")); return; }
            }
        }
        System.out.println("fine");
    }
}
