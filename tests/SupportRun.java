package sa.urtv.screensaver;

/** For tests/support_test.mjs: a = what, then its words. */
public final class SupportRun {
    public static void main(String[] a) {
        switch (a[0]) {
            case "paid": System.out.println(Support.paid(a[1], a[2], a[3])); break;
            case "why": System.out.println(Support.why(a[1])); break;
            case "clean": System.out.println("[" + Support.clean(a[1]) + "]"); break;
            case "games": { int g = 0; long last = 0; StringBuilder o = new StringBuilder(); for (int i = 1; i < a.length; i++) { long at = Long.parseLong(a[i]) * 1000 + 1_000_000_000L; g = Support.games(g, last, at); last = at; if (Support.due(g)) { o.append(i).append(' '); g = 0; } } System.out.println(o.toString().trim()); break; }
            default: System.out.println(Support.random() + " " + Support.random() + " " + Support.on());
        }
    }
}
