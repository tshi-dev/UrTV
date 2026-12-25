package sa.urtv.home;

import java.util.Map;
import java.util.TreeMap;

/**
 * 4.4 (speed): the launcher's own settings files the home is drawn from, as one word for SnapFresh: WHOLE files, so a setting added to one of them later
 * counts by itself. Left out are only the names after a file's own (they draw nothing, or the state says them another way); every other settings file of
 * the launcher has its reason in tests/perf_snapshot_test.py, which fails on a file or a left-out name it does not know. The values never leave this
 * class (a file may hold the PIN's hash): the word is a hash. No Android: tests/PerfSnapRun.java.
 */
final class HomeDrawn {
    private HomeDrawn() {}

    interface Files { Map<String, ?> all(String file); }

    static final String[][] FILES = {
        {"MainActivity", "wallpaper", "wallpaperAt", "wallNight", "wallSmallNight", "photoIndex", "photoIndexAt", "ownRev", "homePacksRev",   // whose turn it is: the photo shown is in the state itself
            "glass_key", "glass_hi", "glass_lo", "glass_home_light",   // follow the photo and the light: both in the state
            "options_hint", "options_hint_en", "options_hint_v"},   // how many times a hint was said
        {"clean_mode"}, {"Parental"}, {"urtv_digits"}, {"debug_flags"},
    };

    static String word(Files files) {
        StringBuilder b = new StringBuilder();
        for (String[] f : FILES) {
            TreeMap<String, Object> m = new TreeMap<>(files.all(f[0]));
            for (int i = 1; i < f.length; i++) m.remove(f[i]);
            String all = m.toString();
            b.append(Integer.toHexString(all.hashCode())).append('.').append(all.length()).append('|');
        }
        return b.toString();
    }
}
