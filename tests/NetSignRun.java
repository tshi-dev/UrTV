package sa.urtv.home;

/** NetSign for real: tests/net_sign_test.py. A look each minute, as the home's clock does. */
public final class NetSignRun {
    private static void check(String name, Object got, Object want) { System.out.println(name + "\t" + (String.valueOf(want).equals(String.valueOf(got)) ? "ok" : got + ", wanted " + want)); }

    private static final long M = 60_000L;
    private static long now;

    /** {@code minutes} looks, one a minute: 1 fine, 0 cut; {@code knows}: this TV's Android has validated a network before */
    private static String minutes(NetSign s, int minutes, boolean network, boolean validated, boolean knows, boolean clockSet) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < minutes; i++, now += M) b.append(s.online(network, validated, knows, clockSet, now) ? 1 : 0);
        return b.toString();
    }

    private static NetSign fresh() { now = 100 * M; return new NetSign(); }

    public static void main(String[] a) {
        NetSign s = fresh();
        check("a validated network is fine", minutes(s, 30, true, true, true, true), "111111111111111111111111111111");
        check("no network is said at once", minutes(s, 2, false, false, true, true), "00");
        check("and back at once", minutes(s, 2, true, true, true, true), "11");
        s = fresh();
        check("the router is on and the line is cut: after two minutes", minutes(s, 8, true, false, true, true), "11000000");
        check("the line is back and Android says so: at once", minutes(s, 3, true, true, true, true), "111");
        s = fresh();
        check("a maker that never validates is never called cut", minutes(s, 60, true, false, false, true).contains("0"), false);
        check("and no network is still said on it", minutes(s, 1, false, false, false, true), "0");
        s = fresh();
        minutes(s, 1, true, false, true, true);
        check("Android's word that comes late, after a sleep, is nothing yet", minutes(s, 1, true, true, true, true), "1");
        s = fresh();
        minutes(s, 1, true, false, true, true);
        now += 60 * M;
        check("back after an hour in an app: the counting begins again", minutes(s, 2, true, false, true, true), "11");
        s = fresh();
        check("a TV that woke in 1970 judges nothing", minutes(s, 10, true, false, true, false), "1111111111");
        check("and counts from the moment its clock is right", minutes(s, 3, true, false, true, true), "110");
        s = fresh();
        minutes(s, 8, true, false, true, true);
        now += 30 * M;
        check("it was cut before they went to an app: still cut at the return, until it is known better", minutes(s, 1, true, false, true, true), "0");
        check("an answer of Android's ends it", minutes(s, 1, true, true, true, true), "1");
    }
}
