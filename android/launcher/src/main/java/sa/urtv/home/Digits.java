package sa.urtv.home;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * The digits of this app's screens (Java UI): the screensaver's «الأرقام» setting, hindi or latin, read the way the launcher reads its other
 * settings (ConfigProvider, through ConfigSnapshot) and kept for the next start, so a screen opened alone (a «تلاوة وأذان» one) has it too.
 * Every number a screen shows goes through of(); the conversion itself is DigitsText.
 */
public final class Digits {
    private static final String PREFS = "urtv_digits";
    private static volatile boolean latin, clock24;

    private Digits() {}

    public static boolean latin() { return latin; }

    /** the screensaver's «ساعة ٢٤» setting (ClockText writes the times); off, the 12-hour clock, is what it always was */
    public static boolean clock24() { return clock24; }

    /** a screen's start: the last known setting at once, then what the screensaver says now */
    public static void init(Context c) {
        SharedPreferences sp = c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        latin = sp.getBoolean("latin", S.en());   // R-1008: never chosen: 0123 with English, as the screensaver has it (docs/ENGLISH.md)
        clock24 = sp.getBoolean("clock24", false);
        remember(c, ConfigSnapshot.ui(c));   // 4.4 QA-11: the kept answer; the fresh one is read on a thread (ConfigSnapshot.ui) and passed to remember there
    }

    /** a screen in a process of its own (S.reread): the last known setting, read from the file again; the screensaver is not asked */
    @SuppressWarnings("deprecation")
    public static void reread(Context c) {
        SharedPreferences sp = c.getSharedPreferences(PREFS, Context.MODE_MULTI_PROCESS);
        latin = sp.getBoolean("latin", S.en());
        clock24 = sp.getBoolean("clock24", false);
    }

    /** the home screen's minute tick already reads the snapshot: it passes it on */
    static void remember(Context c, ConfigSnapshot snap) {
        S.remember(c, snap);   // «اللغة» travels the same road (docs/ENGLISH.md)
        if (snap == null || snap.fragment == null) return;   // the screensaver is missing: what was known stays
        boolean now = S.unheard() ? latin : snap.latin(), now24 = snap.clock24();   // R-1008: «١ of ٤» in the trial of a TV just set to English
        if (now == latin && now24 == clock24) return;
        latin = now;
        clock24 = now24;
        c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("latin", now).putBoolean("clock24", now24).apply();
    }

    /** a text with the setting's digits */
    public static String of(String s) { return DigitsText.convert(s, latin); }
}
