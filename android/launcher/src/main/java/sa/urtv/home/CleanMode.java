package sa.urtv.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;

import java.util.Set;

/**
 * «الوضع البسيط» (until 4.3 «UrTV النظيف»; one switch): a clock and your apps. It is a MASK over the home, kept in this file of its own: not one of the person's settings (the look,
 * the layout, the cards, the parts that are off, the buttons, the favourites) is written over, so there is nothing to put back: the home reads this and draws another home
 * (ConfigSnapshot.simple), and with the switch off it draws the person's own again, after an update or a restart too, with whatever was changed in the settings meanwhile.
 * A TV that used «UrTV النظيف» in 4.3 keeps that home ({@link #look}): the person's own look with 4.3's mask over it, 4.3's ticks, its prayer line under the date and its strip.
 * Written by CleanActivity (the family PIN first when one is set) and by the computer's command (DockReceiver SIMPLE, optimize/saver.sh simple). The rules are plain Java (CleanKeep).
 */
final class CleanMode {
    private CleanMode() { }

    static final String PREFS = "clean_mode", ON = "on", KEEP = "extras", APPS = "apps";
    static final String PRAYER = "prayer", PLACE = "place";   // «الصلاة القادمة» and «مكان البطاقة», where 4.3 kept them
    static final String TICKS = "keep", LOOK = "look";   // 4.3's «تخصيص» (its own key and names); which home it draws (4.4's own key: a file without it is 4.3's)

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    static boolean on(Context c) { return prefs(c).getBoolean(ON, false); }

    /** the home draws it now: the person's switch, or a light start after a repair (R-715: nothing is written) */
    static boolean shown(Context c) { return LightStart.on() || on(c); }

    static Set<String> keep(Context c) { return CleanKeep.parse(prefs(c).getString(KEEP, null)); }

    static String prayer(Context c) { return CleanKeep.prayer(prefs(c).getString(PRAYER, null)); }

    static String place(Context c) { return CleanKeep.place(prefs(c).getString(PLACE, null)); }

    static String look(Context c) { return CleanKeep.look(prefs(c).getString(LOOK, null), !prefs(c).getAll().isEmpty()); }

    static Set<String> ticks(Context c) { return CleanKeep.ticks(prefs(c).getString(TICKS, null), look(c)); }

    /** what the home shows of them now: on a light start the settings and the network, whatever is chosen */
    static Set<String> shownTicks(Context c) { return LightStart.on() ? new java.util.HashSet<>(java.util.Arrays.asList(CleanKeep.SETTINGS, CleanKeep.WIFI)) : ticks(c); }

    static int apps(Context c) { return CleanKeep.apps(prefs(c).getInt(APPS, CleanKeep.DEFAULT_APPS)); }

    /** the day over the clock without its Hijri date while the next prayer stands beside it (the approved picture: one short line) */
    static boolean shortDay(Context c) { return CleanKeep.LINE.equals(prayer(c)); }

    /** the home hears every change of it at once, whoever made it (the page or the computer); it keeps {@code l} itself (the listeners are held weakly) */
    static void listen(Context c, SharedPreferences.OnSharedPreferenceChangeListener l, boolean yes) {
        if (yes) prefs(c).registerOnSharedPreferenceChangeListener(l); else prefs(c).unregisterOnSharedPreferenceChangeListener(l);
    }

    /** every write goes through here: the first one of 4.4 writes down which home this TV has, before the file stops looking like 4.3's (or like a new one) */
    private static SharedPreferences.Editor edit(Context c) { return prefs(c).edit().putString(LOOK, look(c)); }

    static void setOn(Context c, boolean on) { edit(c).putBoolean(ON, on).apply(); tell(c); }

    /**
     * The settings app keeps a copy of this switch (its CleanMask), which its «تلفزيونك» and its screensaver open with: told at once, on a thread, or their first open after a change
     * was still the old one. Each telling says what stands when its turn comes, so the last one is right whatever was pressed meanwhile. An older app does not know the word: it asks as before.
     */
    private static void tell(Context c) {
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            synchronized (CleanMode.class) {
                Bundle b = new Bundle();
                b.putInt("mask", !on(app) ? 0 : SimpleNow.prayer(app) ? 2 : 1);
                try { app.getContentResolver().call(Uri.parse("content://sa.urtv.screensaver.config"), "clean_mask", null, b); } catch (RuntimeException ignored) { }   // not installed, or it did not answer
            }
        }, "clean-tell").start();
    }

    static void setKeep(Context c, Set<String> keep) { edit(c).putString(KEEP, CleanKeep.join(keep)).apply(); }

    static void setPrayer(Context c, String v) { edit(c).putString(PRAYER, CleanKeep.prayer(v)).apply(); if (on(c)) tell(c); }

    static void setPlace(Context c, String v) { edit(c).putString(PLACE, CleanKeep.place(v)).apply(); }

    static void setApps(Context c, int n) { edit(c).putInt(APPS, CleanKeep.apps(n)).apply(); }

    static void setTicks(Context c, Set<String> on) { edit(c).putString(TICKS, CleanKeep.join(CleanKeep.TICKS, on)).apply(); }

    static void setLook(Context c, String v) { edit(c).putString(LOOK, CleanKeep.look(v, false)).apply(); }
}
