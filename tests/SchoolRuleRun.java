package sa.urtv.home;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/** For tests/school_rule_test.py: SchoolRule.java, the minutes, the days, the words and the weather's one word of «صباح المدرسة». */
public final class SchoolRuleRun {
    private static int bad, all;
    private static void say(String what, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + what); all++; if (!ok) bad++; }

    private static final int[] PLAIN = {1448, 4, 10};   // a day of no feast
    private static long d(String s) { return LocalDate.parse(s).toEpochDay(); }
    private static int m(int h, int min) { return h * 60 + min; }
    private static SchoolRule.Plan plan() { SchoolRule.Plan p = new SchoolRule.Plan(); p.on = true; return p; }

    /** "45@390": minutes left and the time they leave; "-" no page */
    private static String at(SchoolRule.Plan p, long day, int minute, boolean ramadan) {
        SchoolRule.Now n = SchoolRule.now(p, day, minute, ramadan);
        return n == null ? "-" : n.left + "@" + n.leave;
    }

    public static void main(String[] a) {
        final long day = d("2026-10-11");   // a Sunday
        SchoolRule.Plan p = new SchoolRule.Plan();
        boolean never = true;
        for (int i = 0; i < 1440; i++) never &= SchoolRule.now(p, day, i, false) == null;
        say("off until it is turned on: no minute of the day has a page", never && !p.on);
        p.on = true;
        say("45 minutes before 6:30, not 46", at(p, day, m(5, 44), false).equals("-") && at(p, day, m(5, 45), false).equals("45@390") && at(p, day, m(6, 18), false).equals("12@390") && at(p, day, m(6, 29), false).equals("1@390"));
        say("at the time and four minutes on it says that they leave, then it is gone by itself", at(p, day, m(6, 30), false).equals("0@390") && at(p, day, m(6, 34), false).equals("0@390") && at(p, day, m(6, 35), false).equals("-"));

        p.second = m(7, 15);
        say("a second time: its minutes begin when the first's are over", at(p, day, m(6, 34), false).equals("0@390") && at(p, day, m(6, 35), false).equals("40@435") && at(p, day, m(7, 19), false).equals("0@435") && at(p, day, m(7, 20), false).equals("-"));
        p.second = m(9, 0);
        say("between two far times there is nothing", at(p, day, m(6, 40), false).equals("-") && at(p, day, m(8, 14), false).equals("-") && at(p, day, m(8, 15), false).equals("45@540"));
        p.second = m(6, 0);
        say("a second time that is the earlier one", Arrays.equals(SchoolRule.times(p, false), new int[] {m(6, 0), m(6, 30)}) && at(p, day, m(5, 30), false).equals("30@360") && at(p, day, m(6, 5), false).equals("25@390"));
        p.second = p.first;
        say("the same time twice is one", SchoolRule.times(p, false).length == 1);

        p = plan();
        p.second = m(7, 15);
        p.ramadan = m(9, 0);
        say("Ramadan has its own time, the second keeps its distance; both are kept", Arrays.equals(SchoolRule.times(p, true), new int[] {m(9, 0), m(9, 45)}) && Arrays.equals(SchoolRule.times(p, false), new int[] {m(6, 30), m(7, 15)}));
        p.ramadan = SchoolRule.NONE;
        say("the same time in Ramadan when none was said", Arrays.equals(SchoolRule.times(p, true), SchoolRule.times(p, false)));
        p.first = m(5, 0); p.second = m(13, 0); p.ramadan = m(13, 0);
        say("no time leaves its own day", SchoolRule.times(p, true)[1] + SchoolRule.AFTER < 1440);
        say("a time that cannot be is the usual one", SchoolRule.time(-7) == m(6, 30) && SchoolRule.time(2000) == m(6, 30) && SchoolRule.time(m(5, 0)) == m(5, 0) && SchoolRule.time(m(13, 0)) == m(13, 0));

        // put away
        p = plan(); p.first = m(13, 0); p.second = m(5, 0); p.ramadan = m(7, 0);
        say("no time of Ramadan is in the night, however far the two are apart", SchoolRule.times(p, true)[0] == m(5, 0) && SchoolRule.times(p, true)[1] == m(7, 0));
        p = plan();
        p.second = m(7, 15);
        p.shutDay = day; p.shutTo = m(6, 30);
        say("«طلعنا» of the first: its page is over, the second's still comes", at(p, day, m(6, 20), false).equals("-") && at(p, day, m(6, 30), false).equals("45@435") && at(p, day, m(7, 0), false).equals("15@435"));
        p.shutTo = SchoolRule.ALL_DAY;
        boolean none = true;
        for (int i = 0; i < 1440; i++) none &= SchoolRule.now(p, day, i, false) == null;
        say("Back: nothing more that day, and the next day it is there again", none && at(p, day + 1, m(6, 20), false).equals("10@390"));

        // the days
        boolean week = true;
        for (long i = d("2024-01-01"); i < d("2033-01-01"); i++) week &= SchoolRule.weekday(i) == LocalDate.ofEpochDay(i).getDayOfWeek().getValue() % 7;
        say("Sunday is 0 and Saturday 6, over nine years", week);
        p = plan();
        say("Sunday to Thursday at first", SchoolRule.day(p, day, PLAIN, null) == SchoolRule.SCHOOL && SchoolRule.day(p, d("2026-10-15"), PLAIN, null) == SchoolRule.SCHOOL
                && SchoolRule.day(p, d("2026-10-16"), PLAIN, null) == SchoolRule.NOT_THIS_DAY && SchoolRule.day(p, d("2026-10-17"), PLAIN, null) == SchoolRule.NOT_THIS_DAY);
        p.days = 1 << 6;
        say("the days they chose", SchoolRule.day(p, day, PLAIN, null) == SchoolRule.NOT_THIS_DAY && SchoolRule.day(p, d("2026-10-17"), PLAIN, null) == SchoolRule.SCHOOL);
        p = plan();
        p.free = new long[] {day + 1};
        say("one press: that day only", SchoolRule.day(p, day, PLAIN, null) == SchoolRule.SCHOOL && SchoolRule.day(p, day + 1, PLAIN, null) == SchoolRule.PRESSED && SchoolRule.day(p, day + 2, PLAIN, null) == SchoolRule.SCHOOL);
        p = plan();
        long[][] breaks = {{d("2026-11-22"), d("2026-11-26")}, {d("2027-01-10"), d("2027-01-14")}};
        say("a school break, its first and its last day too, and not the days beside it", SchoolRule.day(p, d("2026-11-19"), PLAIN, breaks) == SchoolRule.SCHOOL && SchoolRule.day(p, d("2026-11-22"), PLAIN, breaks) == SchoolRule.BREAK
                && SchoolRule.day(p, d("2026-11-26"), PLAIN, breaks) == SchoolRule.BREAK && SchoolRule.day(p, d("2026-11-29"), PLAIN, breaks) == SchoolRule.SCHOOL);
        say("the last day before a break: its Thursday, not the days before it, not a day inside it, not a day with a school day first; no file, no such day", SchoolRule.last(p, d("2026-11-19"), breaks) && !SchoolRule.last(p, d("2026-11-18"), breaks) && !SchoolRule.last(p, d("2026-11-24"), breaks)
                && !SchoolRule.last(p, d("2026-11-26"), breaks) && !SchoolRule.last(p, d("2026-11-29"), breaks) && SchoolRule.last(p, d("2027-01-07"), breaks) && !SchoolRule.last(p, d("2026-11-19"), null));
        say("the Eids by the house's own date, with no file: three days of Fitr, Arafah and four days of Adha", SchoolRule.day(p, day, new int[] {1448, 9, 30}, null) == SchoolRule.SCHOOL && SchoolRule.day(p, day, new int[] {1448, 10, 1}, null) == SchoolRule.EID
                && SchoolRule.day(p, day, new int[] {1448, 10, 3}, null) == SchoolRule.EID && SchoolRule.day(p, day, new int[] {1448, 10, 4}, null) == SchoolRule.SCHOOL && SchoolRule.day(p, day, new int[] {1448, 12, 8}, null) == SchoolRule.SCHOOL
                && SchoolRule.day(p, day, new int[] {1448, 12, 9}, null) == SchoolRule.EID && SchoolRule.day(p, day, new int[] {1448, 12, 13}, null) == SchoolRule.EID && SchoolRule.day(p, day, new int[] {1448, 12, 14}, null) == SchoolRule.SCHOOL);
        say("the national day and the founding day", SchoolRule.day(p, d("2026-09-23"), PLAIN, null) == SchoolRule.NATIONAL && SchoolRule.day(p, d("2027-02-22"), PLAIN, null) == SchoolRule.FOUNDING && SchoolRule.day(p, d("2026-09-22"), PLAIN, null) == SchoolRule.SCHOOL);

        // the file
        Map<String, Object> ok = new LinkedHashMap<>(), turned = new LinkedHashMap<>(), endless = new LinkedHashMap<>(), odd = new LinkedHashMap<>(), none2 = new LinkedHashMap<>(), file = new LinkedHashMap<>();
        ok.put("from", "2026-11-22"); ok.put("to", "2026-11-26");
        turned.put("from", "2026-11-26"); turned.put("to", "2026-11-22");
        endless.put("from", "2026-01-01"); endless.put("to", "2027-01-01");
        odd.put("from", "2026-02-31"); odd.put("to", 7L);
        file.put("breaks", Arrays.asList(ok, turned, endless, odd, none2, "x", null));
        long[][] read = SchoolRule.breaks(file);
        say("the breaks' file: what is no break is left out, and an odd file is no break at all", read.length == 1 && read[0][0] == d("2026-11-22") && read[0][1] == d("2026-11-26")
                && SchoolRule.breaks(null).length == 0 && SchoolRule.breaks("x").length == 0 && SchoolRule.breaks(Collections.singletonMap("breaks", "x")).length == 0);

        // the wait and the page agree at every minute, whatever was chosen
        boolean same = true, first = true;
        Random r = new Random(45);
        for (int k = 0; k < 400; k++) {
            SchoolRule.Plan q = plan();
            q.first = m(5, 0) + 5 * r.nextInt(97);
            q.second = r.nextInt(3) == 0 ? SchoolRule.NONE : m(5, 0) + 5 * r.nextInt(97);
            q.ramadan = r.nextBoolean() ? SchoolRule.NONE : m(7, 0) + 5 * r.nextInt(73);
            if (r.nextInt(4) == 0) { q.shutDay = day; q.shutTo = q.first; }
            boolean ram = r.nextBoolean();
            int last = -1;
            for (int i = 0; i < 1440; i++) {
                SchoolRule.Now n = SchoolRule.now(q, day, i, ram);
                int w = SchoolRule.wait(q, day, i, ram, 10);
                same &= (w == 0) == (n != null) && w >= 0 && w <= 10;
                if (w > 0) for (int j = i; j < Math.min(1440, i + w); j++) same &= SchoolRule.now(q, day, j, ram) == null;
                if (n != null) first &= n.left >= 0 && n.left <= SchoolRule.BEFORE && (n.left == 0 || n.left == n.leave - i) && (last <= 0 || n.left == last - 1 || n.left == 0 || n.leave > i);
                last = n == null ? -1 : n.left;
            }
        }
        say("who waits as long as it is told misses no minute of a page (400 plans, every minute of a day)", same);
        say("the minutes are never more than 45, never less than none", first);

        // the words
        say("a word and whose it is, with either comma", Arrays.equals(SchoolRule.word("رياضة، سارة"), new String[] {"رياضة", "سارة"}) && Arrays.equals(SchoolRule.word("Art, Sara"), new String[] {"Art", "Sara"}) && Arrays.equals(SchoolRule.word("فنية"), new String[] {"فنية", ""}));
        say("«اليوم» typed before it is not said twice, and a name alone is the word", Arrays.equals(SchoolRule.word("اليوم رياضة، سارة"), new String[] {"رياضة", "سارة"}) && Arrays.equals(SchoolRule.word("، سارة"), new String[] {"سارة", ""}) && Arrays.equals(SchoolRule.word(""), new String[] {"", ""})
                && Arrays.equals(SchoolRule.word(null), new String[] {"", ""}) && Arrays.equals(SchoolRule.word("  ،  "), new String[] {"", ""}));
        String big = String.join("", Collections.nCopies(60, "\uD83D\uDE00"));
        say("one line, no more than there is room for, no sign cut in two", SchoolRule.clean(" a\n b\t<i>|c ").equals("a b i c") && SchoolRule.clean(big).codePointCount(0, SchoolRule.clean(big).length()) == SchoolRule.LONG && !Character.isHighSurrogate(SchoolRule.clean(big).charAt(SchoolRule.clean(big).length() - 1)));

        // the weather
        say("a jacket at 16 or less, water at 32 or more, else only how it is", SchoolRule.take(16, 0) == SchoolRule.JACKET && SchoolRule.take(-2, 3) == SchoolRule.JACKET && SchoolRule.take(16.4, 0) == SchoolRule.PLAIN && SchoolRule.take(31.9, 0) == SchoolRule.PLAIN && SchoolRule.take(32, 0) == SchoolRule.WATER);
        say("an umbrella when it rains, cold or warm; snow, fog and clouds are not rain", SchoolRule.take(12, 61) == SchoolRule.UMBRELLA && SchoolRule.take(34, 95) == SchoolRule.UMBRELLA && SchoolRule.take(20, 51) == SchoolRule.UMBRELLA && SchoolRule.take(20, 82) == SchoolRule.UMBRELLA
                && SchoolRule.take(20, 45) == SchoolRule.PLAIN && SchoolRule.take(20, 3) == SchoolRule.PLAIN && SchoolRule.take(1, 71) == SchoolRule.JACKET);

        // Ramadan's question
        p = plan();
        say("Ramadan's time is asked about from the day before it, once a year", !SchoolRule.asks(p, new int[] {1448, 8, 29}, 0) && SchoolRule.asks(p, new int[] {1448, 9, 1}, 0) && SchoolRule.asks(p, new int[] {1448, 9, 12}, 1447) && !SchoolRule.asks(p, new int[] {1448, 9, 12}, 1448) && SchoolRule.asks(p, new int[] {1449, 9, 1}, 1448));
        p.ramadan = m(9, 0);
        boolean kept = SchoolRule.asks(p, new int[] {1448, 9, 1}, 0);
        p.ramadan = SchoolRule.NONE; p.on = false;
        say("not when another time is kept, and never while it is off", !kept && !SchoolRule.asks(p, new int[] {1448, 9, 1}, 0));

        // the days by one press
        long[] f = SchoolRule.free(new long[] {day - 3, day - 1, day}, day, day + 1, true);
        say("the pressed days: the old ones go, one more is kept once, a second press takes it back", Arrays.equals(f, new long[] {day, day + 1}) && Arrays.equals(SchoolRule.free(f, day, day + 1, true), f) && Arrays.equals(SchoolRule.free(f, day, day + 1, false), new long[] {day}));
        System.out.println(all + " cases");
        System.exit(bad == 0 ? 0 : 1);
    }
}
