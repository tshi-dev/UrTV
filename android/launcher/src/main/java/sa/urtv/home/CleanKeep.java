package sa.urtv.home;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * «الوضع البسيط»: what stays beside the clock, the date, the apps and the settings, as plain rules (no Android: tests/CleanKeepRun.java runs it): the extras' names, their
 * order on the page, the default, parse and join, and how many apps. The clock, the date, the apps and the settings are not here: they always stay.
 */
final class CleanKeep {
    private CleanKeep() { }

    /** the next prayer, the weather and the team's match, each one line; and «تبديل المنظر», the scenes (or photos) taking turns */
    static final String PRAYER = "prayer", WEATHER = "weather", MATCH = "match", SCENES = "scenes";
    static final String[] OPTIONS = {PRAYER, WEATHER, MATCH, SCENES};
    /** before the person chooses: the approved picture */
    static final String DEFAULT_KEEP = PRAYER + "," + SCENES;
    /** «عدد التطبيقات» */
    static final int[] APPS = {3, 5, 7};
    static final int DEFAULT_APPS = 5;

    /** «prayer,match» as a set: only the known names, in the order of OPTIONS; null (never set) is the default */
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

    /** a TV that had «UrTV النظيف» (4.3) and never saw this page: its own answer about the prayer («none», «line» or «card») decides the prayer line */
    static String from43(String prayer) { return "none".equals(prayer) ? SCENES : DEFAULT_KEEP; }

    static int apps(int n) { for (int a : APPS) if (a == n) return n; return DEFAULT_APPS; }

    /** only names the page has, for the computer's command: null when one is unknown */
    static Set<String> strict(String csv) {
        Set<String> out = parse(csv);
        for (String s : csv.split(",")) if (!s.trim().isEmpty() && !out.contains(s.trim())) return null;
        return out;
    }
}
