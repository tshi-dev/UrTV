package sa.urtv.screensaver;

import android.content.Context;
import android.content.res.Configuration;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The screens' words in «اللغة» (docs/ENGLISH.md). Every Arabic text a screen shows goes through t(): S.t("حفظ") is "حفظ" with Arabic, the
 * default, and the entry of i18n/en/*.tsv with English (the Arabic when it has none; tests/i18n_test.py fails the build on a missing one).
 * Arabic never reads the table. The setting itself is Prefs.lang() (this app holds it); wrap() reads it for each screen.
 */
final class S {
    private S() { }

    private static volatile String lang = Tr.AR;
    private static volatile Map<String, String> table;
    private static volatile Context app;

    /** the Arabic text in the setting's language, with %s (or %1$s…) filled from args */
    static String t(String ar, Object... args) { String lang = now(); return Tr.t(lang, Tr.EN.equals(lang) ? table() : null, ar, args); }

    /**
     * A word kept for later, e.g. a label in a constant array: S.n("هندية ١٢٣") is the text itself, and marks it for the table (the build
     * test reads S.n literals as it reads S.t ones). The screen shows it with S.tv(label).
     */
    static String n(String ar) { return ar; }

    /** t() for a value that is not a literal here: a text marked with S.n, or one the code got from the table's own words */
    static String tv(String ar, Object... args) { String lang = now(); return Tr.t(lang, Tr.EN.equals(lang) ? table() : null, ar, args); }

    static String lang() { return now(); }
    static boolean en() { return Tr.EN.equals(now()); }

    // ---- both languages at once: the games' phones each read their own, whatever the TV's is (QuizRoom.half gives a phone its part)

    /** the language this thread writes in for a moment (both), else the setting's */
    private static final ThreadLocal<String> side = new ThreadLocal<>();
    private static String now() { String s = side.get(); return s != null ? s : lang; }
    interface Say { String say(); }

    /** t() for a card of a phone: the text in both languages. A name or a question among `args` goes in as it is, one that has two halves with the right one, a number in the digits of each. */
    static String p(String ar, Object... args) {
        Object[] en = args.clone(); for (int i = 0; i < en.length; i++) if (en[i] instanceof String && !letters((String) en[i])) en[i] = DigitsText.convert((String) en[i], true);
        return QuizRoom.both(Tr.t(Tr.AR, null, ar, args), Tr.t(Tr.EN, table(), ar, en));
    }
    /** the same for words that a method of the TV's own screens puts together: S.both(() -> pointsWord(n)) */
    static String both(Say words) { return QuizRoom.both(as(Tr.AR, words), as(Tr.EN, words)); }
    /** the TV's own half of a text that was written for the phones and is on the TV too */
    static String here(String both) { return QuizRoom.half(both, en()); }
    /** the English half is being written: its digits are 123 */
    static boolean forEnglish() { return Tr.EN.equals(side.get()); }
    private static String as(String l, Say words) { side.set(l); try { return words.say(); } finally { side.remove(); } }
    private static boolean letters(String s) { for (int i = 0; i < s.length(); i++) if (Character.isLetter(s.charAt(i))) return true; return false; }
    /** a room opens: the English words are read now, on a thread of their own, before the first card needs them */
    static void ready() { if (table == null) new Thread(() -> table(), "words-en").start(); }

    /** Between two parts of one line: «، » with Arabic, ", " with English (4.4: no «·» or «•» on a screen) */
    static String sep() { return en() ? ", " : "، "; }
    /** between two names that belong together: «سعد ونورة», "Saad and Noura" */
    static String and() { return en() ? " and " : " و"; }

    /** the setting as it is saved now (a service or receiver that shows words calls it before t) */
    static void init(Context c) {
        app = c.getApplicationContext() != null ? c.getApplicationContext() : c;
        Prefs p = new Prefs(c);
        lang = Tr.norm(p.lang());
        sit = p.sit();
    }

    private static volatile String sit = SitSize.USUAL;
    /** «مكان جلوسك» as it was at the last wrap or init: what the screens are drawn for */
    static String sit() { return sit; }
    /** the person's letters for a page that counts in the screen's px: the TV's own size and «مكان جلوسك» together (TextScale's fit to a small screen is not in it) */
    static float letters(Context c) { return SitSize.font(c.getApplicationContext().getResources().getConfiguration().fontScale, sit); }

    /** Prefs.setLang: the next t() follows at once (an open screen is redrawn by its own code) */
    static void set(String v) { lang = Tr.norm(v); }

    /**
     * For each Activity's attachBaseContext: reads the setting, and with English gives the screen an English configuration (its
     * values-en resources, a left-to-right default). With Arabic it returns base itself (ScreenFit: on a screen of a usual density): the screen is exactly what it was.
     */
    static Context wrap(Context base) {
        init(base);
        base = ScreenFit.fit(base);   // a TV that says twice its density
        base = SitSize.fit(base, sit);   // «مكان جلوسك»
        if (!en()) return base;
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        cfg.setLocale(Locale.ENGLISH);
        return base.createConfigurationContext(cfg);
    }

    /** every i18n/en/*.tsv in the assets, read once, the first time English needs it; empty when there is none */
    private static Map<String, String> table() {
        Map<String, String> m = table;
        if (m != null) return m;
        final Context c = app;
        if (c == null) return java.util.Collections.emptyMap();   // before init: the Arabic words, and the table is read later
        synchronized (S.class) {
            if (table != null) return table;
            m = new HashMap<>();
            try {
                String[] files = c.getAssets().list("i18n/en");
                if (files != null) for (String f : files) {
                    if (!f.endsWith(".tsv")) continue;
                    try (InputStream in = c.getAssets().open("i18n/en/" + f)) {
                        ByteArrayOutputStream b = new ByteArrayOutputStream();
                        byte[] buf = new byte[8192];
                        for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
                        Tr.parse(new String(b.toByteArray(), "UTF-8"), m);
                    }
                }
            } catch (java.io.IOException | RuntimeException ignored) {
                // no table: the Arabic words, never a crash
            }
            table = m;
            return m;
        }
    }
}
