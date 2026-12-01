package sa.urtv.home;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 4.4 «صفوف تحت المفضلة» (a user who compared us with other TV homes): the home's apps by kind, for the rows ▼ past the favourites reveals.
 * There was no categorisation of apps before this one; it is: a few well-known TV apps by package (the remote's own buttons, RemoteButtons), then
 * words in the package name for the kinds Android has no category for (kids, sports), then the category the app itself declares
 * (ApplicationInfo.category, Android 8+), then nothing (an app of no kind is in «كل التطبيقات» only). Plain Java: tests/AppKindsRun.java.
 */
final class AppKinds {
    private AppKinds() { }

    static final String VIDEO = "video", SPORTS = "sports", KIDS = "kids", GAMES = "games", AUDIO = "audio", NEWS = "news", TOOLS = "tools";
    /** the rows in the order they show, each with its name */
    static final String[][] ROWS = {
        {VIDEO, S.n("أفلام ومسلسلات")}, {SPORTS, S.n("رياضة")}, {KIDS, S.n("للصغار")}, {GAMES, S.n("ألعاب")},
        {AUDIO, S.n("صوتيات")}, {NEWS, S.n("أخبار")}, {TOOLS, S.n("أدوات")},
    };
    /** at most this many rows (the home stays short: the person came for the favourites) */
    static final int MAX_ROWS = 5;
    /** 4.4 (the supervisor's review: one app in a row looks empty): a kind row has at least this many apps; the kinds with fewer go together
     *  into «تطبيقات أخرى» when that makes this many, else they stay in «كل التطبيقات» only */
    static final int MIN_APPS = 3;
    static final String OTHER = "other";
    static final String OTHER_TITLE = S.n("تطبيقات أخرى");

    // android.content.pm.ApplicationInfo's CATEGORY_* values (plain Java here, no Android classes)
    static final int CAT_UNDEFINED = -1, CAT_GAME = 0, CAT_AUDIO = 1, CAT_VIDEO = 2, CAT_IMAGE = 3, CAT_SOCIAL = 4, CAT_NEWS = 5, CAT_MAPS = 6,
            CAT_PRODUCTIVITY = 7, CAT_ACCESSIBILITY = 8;

    private static final Map<String, String> KNOWN = new LinkedHashMap<>();
    static {
        for (String p : new String[] {RemoteButtons.YOUTUBE_APP, RemoteButtons.NETFLIX_APP, RemoteButtons.PRIME_APP, RemoteButtons.DISNEY_APP,
                "com.crunchyroll.crunchyroid", "com.sonyliv", SuggestedApps.SMARTTUBE, SuggestedApps.VLC, SuggestedApps.PLAYER,
                "com.google.android.videos", "com.google.android.apps.youtube.unplugged", "com.apple.atve.androidtv.appletv"}) KNOWN.put(p, VIDEO);
        KNOWN.put("com.google.android.youtube.tvkids", KIDS);
        KNOWN.put("com.google.android.youtube.tvmusic", AUDIO);
        KNOWN.put("com.spotify.tv.android", AUDIO);
        KNOWN.put("com.anghami", AUDIO);
        for (String p : new String[] {"com.android.tv.settings", "com.google.android.tv.settings", SuggestedApps.TVBRO, SuggestedApps.OPENSHELF,
                SuggestedApps.DOCTOR, "com.android.vending", "com.google.android.apps.tv.launcherx", "com.android.chrome"}) KNOWN.put(p, TOOLS);
    }

    /** words of a package name that say kids or sports (Android has no category for either) */
    private static final String[] KIDS_WORDS = {"kids", "kid", "junior", "cartoon", "cartoons", "toons", "spacetoon", "baby"};
    private static final String[] SPORTS_WORDS = {"bein", "ssc", "dazn", "espn", "fifa", "uefa", "nba", "nfl", "kooora", "yallakora", "f1tv", "motogp", "eurosport"};

    /**
     * The kind of one app: {@code matchApp} is the package of «تطبيق المباريات» (null or "" when none: it is a sports app whatever it says);
     * {@code category} is the app's ApplicationInfo.category. Null: no kind.
     */
    static String of(String pkg, int category, String matchApp) {
        if (pkg == null || pkg.isEmpty()) return null;
        if (pkg.startsWith("sa.urtv.")) return TOOLS;   // ours: the settings and games app, the add-ons, the doctor
        if (matchApp != null && matchApp.equals(pkg) && !SuggestedApps.PLAYER.equals(pkg)) return SPORTS;
        String known = KNOWN.get(pkg);
        if (known != null) return known;
        for (String w : words(pkg)) {
            for (String k : KIDS_WORDS) if (w.equals(k) || w.endsWith("kids")) return KIDS;
            if (w.contains("sport")) return SPORTS;
            for (String s : SPORTS_WORDS) if (w.equals(s)) return SPORTS;
        }
        switch (category) {
            case CAT_VIDEO: return VIDEO;
            case CAT_GAME: return GAMES;
            case CAT_AUDIO: return AUDIO;
            case CAT_NEWS: return NEWS;
            case CAT_PRODUCTIVITY: case CAT_ACCESSIBILITY: case CAT_MAPS: return TOOLS;
            default: return null;
        }
    }

    /** the parts of a package name, lower case: "net.mbc.shahidKids" gives net, mbc, shahidkids */
    static List<String> words(String pkg) {
        List<String> out = new ArrayList<>();
        for (String w : pkg.toLowerCase(Locale.ROOT).split("[._\\-]")) if (!w.isEmpty()) out.add(w);
        return out;
    }

    /** a row's name by its key (Arabic; S.tv on the screen) */
    static String title(String kind) {
        for (String[] r : ROWS) if (r[0].equals(kind)) return r[1];
        return OTHER.equals(kind) ? OTHER_TITLE : "";
    }

    /**
     * The rows to show: for each kind in ROWS order, the apps of that kind in the order given (the home's own order), at most
     * {@code perRow}; a kind with no app has no row; at most MAX_ROWS rows. {@code kinds} is the kind of each app, in the same order.
     */
    static List<String[]> rows(List<String> pkgs, List<String> kinds, int perRow) {
        List<String[]> out = new ArrayList<>();
        if (pkgs == null || kinds == null || pkgs.size() != kinds.size() || perRow < 1) return out;
        List<String> other = new ArrayList<>();
        other.add(OTHER);
        for (String[] r : ROWS) {
            List<String> in = new ArrayList<>();
            in.add(r[0]);
            for (int i = 0; i < pkgs.size() && in.size() <= perRow; i++) if (r[0].equals(kinds.get(i)) && !in.contains(pkgs.get(i))) in.add(pkgs.get(i));
            if (in.size() - 1 >= Math.min(MIN_APPS, perRow)) { if (out.size() < MAX_ROWS) out.add(in.toArray(new String[0])); }
            else for (int k = 1; k < in.size(); k++) if (other.size() <= perRow && !other.contains(in.get(k))) other.add(in.get(k));
        }
        if (other.size() - 1 >= Math.min(MIN_APPS, perRow) && out.size() < MAX_ROWS) out.add(other.toArray(new String[0]));
        return out;
    }
}
