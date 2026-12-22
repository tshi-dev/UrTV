package sa.urtv.home;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Set;

/**
 * «الوضع البسيط» (until 4.3 «UrTV النظيف»; one switch): a clock and your apps. It is a MASK over the home, kept in this file of its own: not one of the person's settings (the look,
 * the layout, the cards, the parts that are off, the buttons, the favourites) is written over, so there is nothing to put back: the home reads this and draws another home
 * (ConfigSnapshot.simple), and with the switch off it draws the person's own again, after an update or a restart too, with whatever was changed in the settings meanwhile.
 * Written by CleanActivity (the family PIN first when one is set) and by the computer's command (DockReceiver SIMPLE, optimize/saver.sh simple). The rules are plain Java (CleanKeep).
 */
final class CleanMode {
    private CleanMode() { }

    static final String PREFS = "clean_mode", ON = "on", KEEP = "extras", APPS = "apps";
    static final String PRAYER = "prayer", PLACE = "place";   // «الصلاة القادمة» and «مكان البطاقة», where 4.3 kept them

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    static boolean on(Context c) { return prefs(c).getBoolean(ON, false); }

    static Set<String> keep(Context c) { return CleanKeep.parse(prefs(c).getString(KEEP, null)); }

    static String prayer(Context c) { return CleanKeep.prayer(prefs(c).getString(PRAYER, null)); }

    static String place(Context c) { return CleanKeep.place(prefs(c).getString(PLACE, null)); }

    static int apps(Context c) { return CleanKeep.apps(prefs(c).getInt(APPS, CleanKeep.DEFAULT_APPS)); }

    /** the day over the clock without its Hijri date while the next prayer stands beside it (the approved picture: one short line) */
    static boolean shortDay(Context c) { return CleanKeep.LINE.equals(prayer(c)); }

    /** the home hears every change of it at once, whoever made it (the page or the computer); it keeps {@code l} itself (the listeners are held weakly) */
    static void listen(Context c, SharedPreferences.OnSharedPreferenceChangeListener l, boolean yes) {
        if (yes) prefs(c).registerOnSharedPreferenceChangeListener(l); else prefs(c).unregisterOnSharedPreferenceChangeListener(l);
    }

    static void setOn(Context c, boolean on) { prefs(c).edit().putBoolean(ON, on).apply(); }

    static void setKeep(Context c, Set<String> keep) { prefs(c).edit().putString(KEEP, CleanKeep.join(keep)).apply(); }

    static void setPrayer(Context c, String v) { prefs(c).edit().putString(PRAYER, CleanKeep.prayer(v)).apply(); }

    static void setPlace(Context c, String v) { prefs(c).edit().putString(PLACE, CleanKeep.place(v)).apply(); }

    static void setApps(Context c, int n) { prefs(c).edit().putInt(APPS, CleanKeep.apps(n)).apply(); }
}
