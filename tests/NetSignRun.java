package sa.urtv.home;

/** NetSign for real: tests/net_sign_test.py. A look each minute, as the home's clock does. */
public final class NetSignRun {
    private static void check(String name, Object got, Object want) { System.out.println(name + "\t" + (String.valueOf(want).equals(String.valueOf(got)) ? "ok" : got + ", wanted " + want)); }

    private static final long M = 60_000L;
    private static long now;
    private static int questions;

    /** {@code minutes} looks, one a minute: 1 fine, 0 cut; {@code line}: the line works */
    private static String minutes(NetSign s, int minutes, boolean network, boolean validated, boolean line, boolean clockSet) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < minutes; i++, now += M) {
            boolean on = s.online(network, validated, now);
            if (s.due(clockSet, now)) { s.ask(now); questions++; if (s.answer(line)) on = s.online(network, validated, now); }
            b.append(on ? 1 : 0);
        }
        return b.toString();
    }

    private static NetSign fresh() { now = 100 * M; questions = 0; return new NetSign(); }

    public static void main(String[] a) {
        NetSign s = fresh();
        check("a validated network is fine, and nobody is asked", minutes(s, 30, true, true, false, true) + " " + questions, "111111111111111111111111111111 0");
        check("no network is said at once", minutes(s, 2, false, false, false, true), "00");
        check("and back at once", minutes(s, 2, true, true, true, true), "11");
        s = fresh();
        check("the router is on and the line is cut: after two minutes and two questions", minutes(s, 8, true, false, false, true), "11100000");
        check("the line is back and Android says so: at once", minutes(s, 3, true, true, true, true), "111");
        s = fresh();
        minutes(s, 6, true, false, false, true);
        check("the line is back and Android never says so: our next question does", minutes(s, 4, true, false, true, true), "1111");
        s = fresh();
        check("a maker that never validates is never called cut", minutes(s, 60, true, false, true, true).contains("0"), false);
        check("and is asked four times an hour", questions, 4);
        s = fresh();
        minutes(s, 3, true, false, false, true);
        check("one question without an answer is nothing yet; the next one answers", minutes(s, 5, true, false, true, true), "11111");
        s = fresh();
        minutes(s, 1, true, false, false, true);
        now += 60 * M;
        check("back after an hour in an app: the counting begins again", minutes(s, 3, true, false, false, true), "111");
        s = fresh();
        check("a TV that woke in 1970 judges nothing", minutes(s, 10, true, false, false, false) + " " + questions, "1111111111 0");
        s = fresh();
        s.online(true, false, now);
        now += 2 * M;
        s.online(true, false, now);
        s.ask(now);
        check("one question at a time", s.due(true, now + 5 * M), false);
        s.online(true, true, now + M);
        check("an answer that comes after Android's own word changes nothing", s.answer(false) + " " + s.online(true, false, now + 2 * M), "false true");
        s = fresh();
        minutes(s, 8, true, false, false, true);
        now += 30 * M;
        check("it was cut before they went to an app: still cut at the return, until it is known better", minutes(s, 1, true, false, false, true), "0");
    }
}
