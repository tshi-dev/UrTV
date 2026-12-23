package sa.urtv.home;

/** DuaAfter's times on a JVM (tests/people_ideas_test.py). Prints FAIL lines; none is a pass. */
public class PeopleIdeasRun {
    static final long MIN = 60_000L, HOUR = 60 * MIN;
    // Fajr, Dhuhr, Asr, Maghrib, Isha of one day, in ms
    static final long[] AT = {5 * HOUR, 12 * HOUR, 15 * HOUR, 17 * HOUR, 19 * HOUR};

    static void is(String name, String id, int want) { is(name, id == null ? -1 : DuaAfter.prayer(id), want); }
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
        midnight();
        String a1 = DuaAfter.id(5, 1000 * HOUR), b1 = DuaAfter.id(5, 1000 * HOUR + 2 * MIN);
        if (!DuaAfter.same(a1, b1) || DuaAfter.same(a1, DuaAfter.id(4, 1000 * HOUR)) || DuaAfter.same(a1, DuaAfter.id(5, 1024 * HOUR)) || DuaAfter.same(a1, null) || DuaAfter.same("x@", a1)) System.out.println("FAIL same");
        System.out.println("done");
    }

    /** 23:50 to 00:10, each minute, as the home asks: the day's five times change at midnight, and last night's Isha comes with them */
    static void midnight() {
        for (int isha : new int[]{23 * 60 + 52, 23 * 60 + 55, 23 * 60 + 58}) for (int end : new int[]{-1, 3, 6}) {   // -1: no adhan on this TV; else it plays so many minutes
            long t0 = 240 * HOUR, at = t0 + isha * MIN;
            String first = null;
            for (int m = 23 * 60 + 50; m <= 24 * 60 + 10; m++) {
                long now = t0 + m * MIN, day = m < 1440 ? t0 : t0 + 24 * HOUR;
                long[] times = {day + 5 * HOUR, day + 12 * HOUR, day + 15 * HOUR, day + 17 * HOUR, day + isha * MIN + (m < 1440 ? 0 : MIN), m < 1440 ? t0 - 24 * HOUR + isha * MIN : at};
                boolean plays = end > 0 && m >= isha && m < isha + end, over = end > 0 && m >= isha + end;
                String id = DuaAfter.due(now, times, 0, plays ? 5 : -1, over ? 5 : -1, over ? at + end * MIN : 0);
                int from = isha + (end > 0 ? end : 4);
                is("Isha " + isha + ", adhan " + end + ", minute " + m, id, m >= from && m < from + 5 ? 5 : -1);
                if (id != null) { if (first == null) first = id; if (!DuaAfter.same(first, id)) System.out.println("FAIL another card after midnight " + first + " " + id); }
            }
        }
    }
}
