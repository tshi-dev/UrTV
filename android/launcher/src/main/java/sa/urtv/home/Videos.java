package sa.urtv.home;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * R-1890 «مقترحات»: the list (urtv-data's content/videos-v1.json, kept as ContentFile keeps every such file) and what this TV has shown of it. Its switch is the screensaver's (Prefs.videos,
 * off until it is pressed; "&videos=1" in the fragment). While there is no list nothing of it exists anywhere: no button, no row. Nothing is sent and nothing is counted.
 */
public final class Videos {
    private Videos() { }

    static final String PATH = "content/videos-v1.json", NAME = "videos-v1.json";
    private static final long OLD_MS = 6 * 3600_000L;
    private static final String SEEN = "seen";
    /** YouTube as the TVs have it: Android TV's, the one for phones that some boxes come with, the Fire TV's */
    static final List<String> YOUTUBE = Arrays.asList("com.google.android.youtube.tv", "com.google.android.youtube", "com.amazon.firetv.youtube");
    private static final ContentFile.Kept FILE = new ContentFile.Kept(NAME, VideosRule.BYTES);

    private static Object from;
    private static List<VideosRule.Video> list = new ArrayList<>();

    /** as last read; never the disk */
    static synchronized List<VideosRule.Video> list() {
        Object now = FILE.value();
        if (now != from) { from = now; list = VideosRule.read(now); }
        return list;
    }

    /** off the screen's thread: the kept list, and a newer one asked for when it is old */
    static void load(Context c) {
        final Context app = c.getApplicationContext();
        FILE.load(app);
        ContentFile.refresh(app, PATH, NAME, OLD_MS, VideosRule.BYTES, (file, copy) -> VideosRule.good(file, FILE.value(), copy));   // read at the next call
    }

    /** for the screensaver's settings, on the provider's thread: is there a list, so that its row may show */
    public static boolean here(Context c) {
        load(c);
        return !list().isEmpty();
    }

    /** the button on the home: chosen in the settings, something to show, and for children only while their apps have the one that plays it */
    static boolean wanted(Context c, ConfigSnapshot cfg) {
        if (cfg == null || cfg.fragment == null || !("&" + cfg.fragment + "&").contains("&videos=1&")) return false;
        return may(c) && !VideosRule.allowed(list(), children(c)).isEmpty();
    }

    /** children are before the TV now: kids mode, their daily time, or a time that was set for them */
    static boolean children(Context c) { return Parental.state(c).kids || WatchTime.theirs(c) || WatchTime.kids(c); }

    /** as the app that plays it: not once the time is over, and in kids mode only when that app is among theirs */
    static boolean may(Context c) {
        ParentalPolicy.State s = Parental.state(c);
        if (WatchTime.over(c)) return false;
        String app = s.kids ? app(c) : null;
        return !s.kids || app != null && s.allowed.contains(app);
    }

    /** this one, for whoever is before the TV at this moment */
    static boolean may(Context c, VideosRule.Video v) { return !VideosRule.allowed(java.util.Collections.singletonList(v), children(c)).isEmpty(); }

    static String app(Context c) {
        return VideosRule.app(YOUTUBE, Dock.keyApp(c, "youtube"), p -> {
            try { return c.getPackageManager().getApplicationInfo(p, 0).enabled; } catch (android.content.pm.PackageManager.NameNotFoundException e) { return false; }
        });
    }

    private static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences("videos", Context.MODE_PRIVATE); }

    /** as the home starts, off the screen's thread: what the button and the page ask is in memory before them */
    static void warm(Context c) { prefs(c).getAll(); children(c); }

    /** the next page, and it counts as shown */
    static List<VideosRule.Video> next(Context c) {
        List<VideosRule.Video> all = list(), may = VideosRule.allowed(all, children(c));
        String kept = prefs(c).getString(SEEN, "");
        List<String> seen = kept.isEmpty() ? new ArrayList<>() : Arrays.asList(kept.split(","));
        List<VideosRule.Video> page = VideosRule.pick(may, seen, new Random());
        prefs(c).edit().putString(SEEN, String.join(",", VideosRule.after(all, may, seen, page))).apply();
        return page;
    }
}
