package sa.urtv.home;

import android.content.Context;
import android.os.SystemClock;

/** R-1008: S itself on a plain JVM (tests/setup_lang_test.py), over the few classes of tests/LangToldStubs.txt: English chosen in the setup before the screensaver is on the TV. */
public final class LangToldRun {
    static int failed;
    static void check(String name, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + "R-1008: " + name); if (!ok) failed++; }
    /** the screensaver answers, long after the last press */
    static void says(Context c, String lang) { SystemClock.now += 60_000; Digits.remember(c, lang == null ? null : new ConfigSnapshot(lang)); }

    public static void main(String[] a) {
        Context c = new Context();
        S.init(c);
        says(c, "en");
        check("nothing chosen here: the screensaver's language is taken, as before", S.en() && sa.urtv.home.setup.SetupLang.told.isEmpty());
        says(c, "ar");
        c = new Context();   // a new TV: nothing kept, no screensaver
        S.set(c, "en");
        says(c, null);
        check("English chosen, no screensaver on the TV yet: English", S.en());
        Digits.init(c);
        check("... and 0123 with it", Digits.latin());
        says(c, "ar");
        check("the screensaver arrives with its default: English and 0123 stay, and it is told", S.en() && Digits.latin() && sa.urtv.home.setup.SetupLang.told.equals(java.util.Arrays.asList("en")));
        check("the choice is kept on the disk until then (the TV may restart in between)", "en".equals(c.getSharedPreferences("", 0).getString("untold", null)));
        S.told(c, "ar");
        says(c, "ar");
        check("told of another choice is not told of this one", S.en());
        S.told(c, "en");
        Digits.remember(c, new ConfigSnapshot("ar"));
        check("told: an answer it gave a moment before does not turn it back", S.en() && Digits.latin() && c.getSharedPreferences("", 0).getString("untold", null) == null);
        says(c, "en");
        says(c, "ar");
        check("told: from then on its word counts (the phone page changes the language)", !S.en() && !Digits.latin());
        System.out.println(failed == 0 ? "ALL PASS" : "FAILED " + failed);
    }
}
