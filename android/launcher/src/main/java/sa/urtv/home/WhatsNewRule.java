package sa.urtv.home;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import sa.urtv.home.phone.Json;

/**
 * 4.4 «الجديد في التحديث» (a user and the owner): what changed for the person, per version, in a small file of the APK (assets/whatsnew/4.4.json; a
 * later version only adds its file), shown on WhatsNewActivity, and offered ONCE in the home's top bar after an update («تحدّث تلفزيونك ✨ شوف وش
 * الجديد», «شوف» / «لاحقاً»). Plain Java (tests/WhatsNewRun.java).
 *
 * The file: {"v": 1, "version": "4.4", "ar": {"new": [...], "better": [...], "fixed": [...]}, "en": {...}}: lines of «جديد», «تحسّن», «انصلح»,
 * 8 to 15 in all, each short, no address; "en" optional (the Arabic stands in for a missing English). A file that breaks a rule is not shown at all.
 */
final class WhatsNewRule {
    private WhatsNewRule() { }

    /** the home's top-bar preferences (MainActivity.NUDGE_PREFS): the build the offer was last decided for; -1: a tester asked for it once more */
    static final String KEY = "whatsnew_seen";
    static final int NONE = 0, SHOW = 1, RECORD = 2;
    static final int MIN_LINES = 8, MAX_LINES = 15, LINE_MAX = 90;
    static final String[] GROUPS = {"new", "better", "fixed"};
    static final String[] TITLES = {S.n("جديد"), S.n("تحسّن"), S.n("انصلح")};

    /**
     * At a start of the home: {@code seen} the build last decided for (0 never, -1 asked again by a tester), {@code current} this build, {@code
     * updated} this app was updated (not freshly installed), {@code hasPage} this version has its file. SHOW: offer it (then record); RECORD: nothing
     * to offer, but remember this build (a fresh install, or a version with no page); NONE: decided already.
     */
    static int decide(int seen, int current, boolean updated, boolean hasPage) {
        if (current <= 0) return NONE;
        if (seen < 0) return hasPage ? SHOW : RECORD;
        if (seen >= current) return NONE;
        if (!hasPage) return RECORD;
        if (seen == 0 && !updated) return RECORD;   // a fresh install: nothing is new to it
        return SHOW;
    }

    /** the file of a version: its own ("4.4.json"), and for a "4.4.1" with none, its "4.4" (whatsnew/ in the APK's assets) */
    static List<String> files(String marketing) {
        List<String> out = new ArrayList<>();
        if (marketing == null || !marketing.matches("[0-9]+(\\.[0-9]+){0,3}")) return out;
        out.add("whatsnew/" + marketing + ".json");
        String[] p = marketing.split("\\.");
        if (p.length > 2) out.add("whatsnew/" + p[0] + "." + p[1] + ".json");
        return out;
    }

    /** A page: its version and its lines, each {group title, line}, in the groups' order. */
    static final class Page {
        final String version;
        final List<String[]> lines = new ArrayList<>();
        Page(String version) { this.version = version; }
    }

    /** the page of a file in the language asked (English falls back to the Arabic), or null when the file breaks a rule */
    static Page parse(String json, boolean english) {
        Map<String, Object> root;
        try {
            root = Json.parseObject(json == null ? "" : json.trim());
        } catch (Json.Bad e) {
            return null;
        }
        if (!Long.valueOf(1).equals(root.get("v")) || !(root.get("version") instanceof String) || !((String) root.get("version")).matches("[0-9]+(\\.[0-9]+){1,3}")) return null;
        Page ar = lines((String) root.get("version"), root.get("ar"));
        if (ar == null || !english) return ar;
        Page en = root.containsKey("en") ? lines(ar.version, root.get("en")) : null;
        return en != null ? en : ar;
    }

    private static Page lines(String version, Object part) {
        if (!(part instanceof Map)) return null;
        Map<?, ?> m = (Map<?, ?>) part;
        Page p = new Page(version);
        for (Object k : m.keySet()) {
            boolean known = false;
            for (String g : GROUPS) known |= g.equals(k);
            if (!known) return null;   // a group the page has no title for
        }
        for (int g = 0; g < GROUPS.length; g++) {
            Object list = m.get(GROUPS[g]);
            if (list == null) continue;
            if (!(list instanceof List)) return null;
            for (Object x : (List<?>) list) {
                if (!(x instanceof String) || !fits((String) x)) return null;
                p.lines.add(new String[] {TITLES[g], ((String) x).trim()});
            }
        }
        return p.lines.size() >= MIN_LINES && p.lines.size() <= MAX_LINES ? p : null;
    }

    /** one short line: not empty, at most LINE_MAX, no line break, no address */
    static boolean fits(String s) {
        String t = s.trim(), l = t.toLowerCase(java.util.Locale.ROOT);
        return !t.isEmpty() && t.length() <= LINE_MAX && t.indexOf('\n') < 0 && !l.contains("http") && !l.contains("www.");
    }

    /** the page's title: «الجديد في التحديث ٤.٤» (the TV's digits) */
    static String title(String version, boolean latin) { return title(NEW_IN, version, latin); }
    static final String NEW_IN = S.n("الجديد في التحديث %s");
    /** {@code words}: NEW_IN in the person's language */
    static String title(String words, String version, boolean latin) { return words.replace("%s", DigitsText.convert(version, latin)); }
}
