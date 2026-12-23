package sa.urtv.home.setup;

/** tests/dev_help_test.py: DevWay, the way to USB debugging on this TV alone */
public final class DevWayRun {
    static String way(String maker, int sdk, boolean googleTv) { return DevWay.steps(maker, sdk, googleTv) == DevWay.NEW ? "new" : "old"; }

    public static void main(String[] a) {
        String[][] tvs = {{"TCL", "TCL"}, {"Xiaomi", "Redmi"}, {"Xiaomi", "Xiaomi"}, {"Sony", "BRAVIA"}, {"SKYWORTH", "SKYWORTH"}, {"SkyworthDigital", "X"}, {"CVTE", "tcl"}, {"Philips", "Philips"}, {"Semitech", "Mint"}, {null, null}, {"", " "}};
        StringBuilder b = new StringBuilder();
        for (String[] t : tvs) b.append('[').append(DevWay.maker(t[0], t[1])).append(']');
        System.out.println("makers=" + b);
        System.out.println("steps=" + way(DevWay.TCL, 30, false) + " " + way(DevWay.TCL, 28, false) + " " + way(DevWay.SONY, 30, false) + " " + way(DevWay.XIAOMI, 30, false) + " " + way(DevWay.XIAOMI, 30, true)
            + " " + way(DevWay.SKYWORTH, 29, false) + " " + way("", 30, false) + " " + way("", 31, false) + " " + way("", 34, true));
        System.out.println("three=" + DevWay.NEW.length + DevWay.OLD.length);
    }
}
