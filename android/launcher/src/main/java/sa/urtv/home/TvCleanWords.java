package sa.urtv.home;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Environment;
import android.os.StatFs;

import java.util.Locale;

import sa.urtv.home.setup.TvCleaner;

/** «تنظيف التلفزيون»: its numbers and what is said after it, for the page and for the home's button. R-1540: a number stands here only when it was read, and nothing says the TV is quicker. */
final class TvCleanWords {
    private TvCleanWords() { }

    /** the room free for apps now, bytes; -1: not read */
    static long room() { try { return new StatFs(Environment.getDataDirectory().getPath()).getAvailableBytes(); } catch (RuntimeException e) { return -1; } }

    /** the memory apps can have now, bytes; -1: not read */
    static long memory(Context c) {
        try {
            ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
            ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(m);
            return m.availMem > 0 ? m.availMem : -1;
        } catch (RuntimeException e) { return -1; }
    }

    /** «١٫٤ جيجابايت», «٤٢٠ ميجابايت», as the TV's own settings count them (1000) */
    static String size(long bytes) {
        if (bytes >= 999_500_000L) {
            String n = String.format(Locale.ROOT, "%.1f", bytes / 1e9);
            if (n.endsWith(".0")) n = n.substring(0, n.length() - 2);
            return S.t("%s جيجابايت", Digits.of(n.replace('.', '٫')));
        }
        return S.t("%s ميجابايت", Digits.of(String.valueOf(Math.round(Math.max(0, bytes) / 1e6))));
    }

    private static String n(int n) { return Digits.of(String.valueOf(n)); }

    /** «٤ تطبيقات» */
    static String apps(int n) { return n == 1 ? S.t("تطبيق واحد") : n == 2 ? S.t("تطبيقين") : n <= 10 ? S.t("%s تطبيقات", n(n)) : S.t("%s تطبيق", n(n)); }

    static String off(int n) { return n == 0 ? S.t("ما فيه شي موقوف") : n == 1 ? S.t("واحد موقوف") : n == 2 ? S.t("اثنين موقوفة") : S.t("%s موقوفة", n(n)); }

    /** «سكّرنا ٤ تطبيقات»; "" when none was closed or nobody read it */
    static String closed(int n) {
        return n < 1 ? "" : n == 1 ? S.t("سكّرنا تطبيق واحد") : n == 2 ? S.t("سكّرنا تطبيقين") : n <= 10 ? S.t("سكّرنا %s تطبيقات", n(n)) : S.t("سكّرنا %s تطبيق", n(n));
    }

    /** R-1747: how many of those that were to be closed are open still: Android opened them again, or they began to play; "" when none is, or nobody read it */
    static String stayed(int closed, int wanted) {
        int n = closed < 0 ? 0 : wanted - closed;
        return n < 1 ? "" : n == 1 ? S.t("باقي واحد مفتوح") : n == 2 ? S.t("باقي اثنين مفتوحة") : S.t("باقي %s مفتوحة", n(n));
    }

    /** the space after the files went: how much was freed, or that it did not change; "" when it was not read */
    static String space(TvCleaner.Done d) {
        return d.freed() ? S.t("فضينا %s", size(d.after - d.before)) : d.before >= 0 && d.after >= 0 ? S.t("المساحة ما تغيّرت") : "";
    }

    /** one line of what was done, each part only when it was: «مسحنا الملفات المؤقتة. سكّرنا ٤ تطبيقات.» */
    static String did(TvCleaner.Done d) {
        StringBuilder b = new StringBuilder();
        for (String s : new String[] {d.trimmed ? S.t("مسحنا الملفات المؤقتة") : "", d.closed == 0 && d.wanted > 0 ? S.t("ما فيه شي تسكّر") : closed(d.closed), stayed(d.closed, d.wanted)}) if (!s.isEmpty()) b.append(b.length() == 0 ? "" : ". ").append(s);
        return b.length() == 0 ? "" : b.append('.').toString();
    }
}
