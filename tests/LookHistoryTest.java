package sa.urtv.screensaver;

import java.util.*;

/** For tests/earlier_looks_test.py: the rules of «شكلك السابق» (LookHistory), on a plain JVM with a clock of its own. */
public final class LookHistoryTest {
    static void check(String what, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + what); }
    static final long MIN = 60_000L, HOUR = 60 * MIN, DAY = 24 * HOUR, T = 1_798_560_000_000L;   // 29 Dec 2026, 16:00 UTC: 19:00 in Riyadh
    static String l(String n) { return "preset=tv\ncards=" + n + "\n-saverPanel=verse"; }
    static String all(LookHistory h, long at) { StringBuilder b = new StringBuilder(LookHistory.values(h.now).get("cards")); for (LookHistory.Was w : h.shown(at)) b.append(' ').append(LookHistory.values(w.look).get("cards")); return b.toString(); }
    static LookHistory of(String... looks) { LookHistory h = new LookHistory(); long t = T - 20 * HOUR; for (String x : looks) { h.note(l(x), t); t += HOUR; } return h; }
    static LookHistory.Was was(LookHistory h, String n) { for (LookHistory.Was w : h.before) if (LookHistory.same(w.look, l(n))) return w; return null; }

    public static void main(String[] a) {
        check("a new TV has the look of now and nothing before it", all(of("a"), T).equals("a"));
        check("one change, two, three: the last first", all(of("a", "b"), T).equals("b a") && all(of("a", "b", "c"), T).equals("c b a") && all(of("a", "b", "c", "d"), T).equals("d c b a"));
        LookHistory h = of("a");
        h.opened();
        for (int i = 0; i < 10; i++) h.note(l("try" + i), T + i * 30 * MIN);
        check("ten small tries in one sitting are one step, however long the settings stay open", all(h, T + 6 * HOUR).equals("try9 a"));
        check("closing begins the ten minutes", h.closed(T + 6 * HOUR) && !h.closed(T + 6 * HOUR));
        h.note(l("x"), T + 6 * HOUR + 9 * MIN);
        check("a change nine minutes after closing is still that sitting", all(h, T + 7 * HOUR).equals("x a"));
        h.note(l("y"), T + 6 * HOUR + 20 * MIN);
        check("eleven minutes after the last one it is a new step", all(h, T + 7 * HOUR).equals("y x a"));
        h = of("a"); h.opened(); h.closed(T);
        h.note(l("b"), T + MIN);
        check("the settings opened and closed with nothing changed: no sitting", all(h, T + HOUR).equals("b a"));
        h = of("a", "b"); h.opened(); h.note(l("c"), T); h.note(l("b"), T + MIN);
        check("tried and taken back: the list is as it was", all(h, T + HOUR).equals("b a"));
        h = of("a", "b", "c");
        h.swap(was(h, "b"), T);
        check("going back swaps: the look of now takes the first earlier place", all(h, T).equals("b c a"));
        h.swap(was(h, "c"), T + MIN);
        check("...and forward again", all(h, T).equals("c b a"));
        h = of("a", "b", "c"); h.swap(was(h, "a"), T);
        check("the one before the last too", all(h, T).equals("a c b"));
        h.note(l("d"), T + MIN);
        check("a change right after going back is a step of its own: what came back is not lost", all(h, T + HOUR).equals("d a c b"));
        h = of("a", "b", "a", "b", "a");
        check("the same look twice is kept once", all(h, T).equals("a b"));
        h = of("a", "b", "c", "d", "e", "f", "g", "h");
        check("five at most", all(h, T).equals("h g f e d c"));
        check("a week later the two last stay, the others are gone", all(h, T + 8 * DAY).equals("h g f") && all(h, T + 400 * DAY).equals("h g f"));
        check("on the sixth day they are all there", all(h, T + 6 * DAY).equals("h g f e d c"));
        h.note(l("i"), T + 8 * DAY);
        check("...and the next change lets the old ones go for good", h.before.size() == 2 && all(h, T + 8 * DAY).equals("i h g"));
        h = of("a", "b", "c", "d");
        check("a TV that wakes in 1970 forgets nothing, and one whose clock ran ahead gives them back when it is right", all(h, 5000).equals("d c b a") && all(h, T).equals("d c b a"));
        h.note(l("e"), 5000);
        check("a change before the TV has found the time is kept without a «when»", all(h, T).equals("e d c b a") && h.before.get(0).left == 0 && LookHistory.when(0, T, TimeZone.getTimeZone("Asia/Riyadh"))[0].isEmpty());
        h = of("a");
        check("a line with «-» in front goes with the look and makes no other one", h.note(l("a").replace("verse", "none"), T) && h.before.isEmpty() && h.now.endsWith("none") && !h.note(h.now, T));
        h = new LookHistory(); h.note(l("couch"), T); h.first(l("own"));
        check("the first update: the person's own home is the look before", all(h, T).equals("couch own") && h.before.get(0).left == 0);
        h.first(l("late"));
        check("...once", all(h, T).equals("couch own"));
        h = new LookHistory(); h.note(l("own"), T); h.first(l("own"));
        check("...and not when it is the look of now", h.before.isEmpty());

        TimeZone z = TimeZone.getTimeZone("Asia/Riyadh");
        String[][] say = {{"5", LookHistory.SOON, ""}, {"70", LookHistory.HOUR, ""}, {"130", LookHistory.TWO, ""}, {"250", LookHistory.HOURS, "4"}, {"" + 11 * 60, LookHistory.MANY, "11"}, {"" + 23 * 60, LookHistory.YESTERDAY, ""},
            {"" + 26 * 60, LookHistory.YESTERDAY, ""}, {"" + 3 * 1440, "يوم السبت", ""}, {"" + 6 * 1440, "يوم الأربعاء", ""}, {"" + 7 * 1440, LookHistory.WEEK_AGO, ""}, {"" + 30 * 1440, LookHistory.LONG, ""}};
        String bad = "";
        for (String[] s : say) { String[] w = LookHistory.when(T - Long.parseLong(s[0]) * MIN, T, z); if (!w[0].equals(s[1]) || !w[1].equals(s[2])) bad += s[0] + " minutes: " + w[0] + w[1] + "; "; }
        check("when it was left, in the words of a person " + bad, bad.isEmpty());
        check("just after midnight an hour is still an hour, not «yesterday»", LookHistory.when(T + 4 * HOUR + 40 * MIN, T + 6 * HOUR, z)[0].equals(LookHistory.HOUR));
        check("a clock set back says nothing", LookHistory.when(T + HOUR, T, z)[0].isEmpty() && LookHistory.day(T + HOUR, T, z).isEmpty());
        check("its day, for the rows after the two last", LookHistory.day(T - HOUR, T, z).equals("اليوم") && LookHistory.day(T - 26 * HOUR, T, z).equals("أمس") && LookHistory.day(T - 3 * DAY, T, z).equals("يوم السبت"));
        Map<String, String> m = new LinkedHashMap<>(); m.put("a", "1\n2\\n=x"); m.put("-b", "");
        check("a value comes back from the text as it went in", LookHistory.values(LookHistory.text(m)).get("a").equals("1\n2\\n=x") && LookHistory.values(LookHistory.text(m)).get("b").isEmpty());
    }
}
