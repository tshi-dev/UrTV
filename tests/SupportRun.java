package sa.urtv.screensaver;

/** For tests/support_test.mjs: a = what, then its words. */
public final class SupportRun {
    public static void main(String[] a) {
        switch (a[0]) {
            case "paid": System.out.println(Support.paid(a[1], a[2], a[3])); break;
            case "why": System.out.println(Support.why(a[1])); break;
            case "clean": System.out.println("[" + Support.clean(a[1]) + "]"); break;
            default: System.out.println(Support.random() + " " + Support.random() + " " + Support.on());
        }
    }
}
