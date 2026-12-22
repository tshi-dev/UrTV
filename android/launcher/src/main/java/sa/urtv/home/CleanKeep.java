package sa.urtv.home;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * «الوضع البسيط»: what stays beside the clock, the date, the apps and the settings, as plain rules (no Android: tests/CleanKeepRun.java runs it): the extras' names, their
 * order on the page, the default, parse and join, and how many apps. The clock, the date, the apps and the settings are not here: they always stay.
 */
final class CleanKeep {
    private CleanKeep() { }

    /** the weather and the team's match, each one line; and «تبديل المنظر», the scenes (or photos) taking turns */
    static final String WEATHER = "weather", MATCH = "match", SCENES = "scenes";
    static final String[] OPTIONS = {WEATHER, MATCH, SCENES};
    /** before the person chooses: the approved picture (with the next prayer's line, below) */
    static final String DEFAULT_KEEP = SCENES;
    /** «الصلاة القادمة»: none / one line after the day (the default) / today's five in one strip (PrayerCardBox says where: «مكان البطاقة»). The names and the values are 4.3's own, so a TV
     *  that chose in «UrTV النظيف» keeps its answer and its place */
    static final String NONE = "none", LINE = "line", CARD = "card", DEFAULT_PRAYER = LINE;
    static final String[] PRAYER_MODES = {NONE, LINE, CARD}, PRAYER_PLACES = {PrayerCardBox.CENTER, PrayerCardBox.BELOW, PrayerCardBox.OPPOSITE};

    static String prayer(String v) { return NONE.equals(v) || CARD.equals(v) ? v : DEFAULT_PRAYER; }

    static String place(String v) { return PrayerCardBox.pos(v); }

    /** the one after (or before) {@code now} in {@code all}; {@code round}: past the end is the start again */
    static String step(String[] all, String now, int d, boolean round) {
        int i = java.util.Arrays.asList(all).indexOf(now), n = all.length;
        return all[round ? (i + d + n) % n : Math.max(0, Math.min(n - 1, i + d))];
    }

    /** is it one of them (the computer's word) */
    static boolean one(String[] all, String v) { return java.util.Arrays.asList(all).contains(v); }
    /** «عدد التطبيقات» */
    static final int[] APPS = {3, 5, 7};
    static final int DEFAULT_APPS = 5;

    /** «weather,match» as a set: only the known names, in the order of OPTIONS; null (never set) is the default */
    static Set<String> parse(String csv) {
        Set<String> given = new LinkedHashSet<>();
        for (String s : (csv == null ? DEFAULT_KEEP : csv).split(",")) given.add(s.trim());
        Set<String> out = new LinkedHashSet<>();
        for (String o : OPTIONS) if (given.contains(o)) out.add(o);
        return out;
    }

    static String join(Set<String> keep) {
        StringBuilder b = new StringBuilder();
        for (String o : OPTIONS) if (keep.contains(o)) b.append(b.length() > 0 ? "," : "").append(o);
        return b.toString();
    }

    static int apps(int n) { for (int a : APPS) if (a == n) return n; return DEFAULT_APPS; }

    /** only names the page has, for the computer's command: null when one is unknown */
    static Set<String> strict(String csv) {
        Set<String> out = parse(csv);
        for (String s : csv.split(",")) if (!s.trim().isEmpty() && !out.contains(s.trim())) return null;
        return out;
    }
}
