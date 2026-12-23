package sa.urtv.home;

/** DuaAfter's times on a JVM (tests/people_ideas_test.py). Prints FAIL lines; none is a pass. */
public class PeopleIdeasRun {
    static final long MIN = 60_000L, HOUR = 60 * MIN;
    // Fajr, Dhuhr, Asr, Maghrib, Isha of one day, in ms
    static final long[] AT = {5 * HOUR, 12 * HOUR, 15 * HOUR, 17 * HOUR, 19 * HOUR};

    static void is(String name, int got, int want) { if (got != want) System.out.println("FAIL " + name + ": " + got + ", not " + want); }

    public static void main(String[] a) {
        long m = AT[3];
        is("before the prayer", DuaAfter.due(m - 1, AT, 0, -1, -1, 0), -1);
        is("no adhan here: not in the first minutes", DuaAfter.due(m + 4 * MIN - 1, AT, 0, -1, -1, 0), -1);
        is("no adhan here: four minutes after", DuaAfter.due(m + 4 * MIN, AT, 0, -1, -1, 0), 4);
        is("no adhan here: gone after five more", DuaAfter.due(m + 9 * MIN, AT, 0, -1, -1, 0), -1);
        is("while the adhan plays", DuaAfter.due(m + 5 * MIN, AT, 0, 4, -1, 0), -1);
        is("while another prayer's adhan plays", DuaAfter.due(m + 5 * MIN, AT, 0, 0, -1, 0), -1);
        is("as soon as the adhan ends", DuaAfter.due(m + 2 * MIN, AT, 0, -1, 4, m + 2 * MIN), 4);
        is("five minutes from its end", DuaAfter.due(m + 7 * MIN - 1, AT, 0, -1, 4, m + 2 * MIN), 4);
        is("then gone", DuaAfter.due(m + 7 * MIN, AT, 0, -1, 4, m + 2 * MIN), -1);
        is("yesterday's end is not today's", DuaAfter.due(m + 1 * MIN, AT, 0, -1, 4, m - 24 * HOUR), -1);
        is("a trial of the adhan before the prayer", DuaAfter.due(m - 5 * MIN, AT, 0, -1, 4, m - 6 * MIN), -1);
        is("a prayer that does not show", DuaAfter.due(m + 5 * MIN, AT, 1 << 4, -1, -1, 0), -1);
        is("another prayer hidden", DuaAfter.due(m + 5 * MIN, AT, 1 << 5, -1, -1, 0), 4);
        int[] ids = {0, 2, 3, 4, 5};
        for (int i = 0; i < 5; i++) is("prayer " + i, DuaAfter.due(AT[i] + 6 * MIN, AT, 0, -1, -1, 0), ids[i]);
        System.out.println("done");
    }
}
