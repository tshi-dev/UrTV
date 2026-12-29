package sa.urtv.home.phone;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/** «تحديث تلفزيوني», the order: the screensaver app first, the launcher last (its process dies when it is replaced). Anything else is not ours and is dropped. */
public final class UpdateOrder {
    public static final String SAVER = "sa.urtv.screensaver", RESCUE = "sa.urtv.rescue", LAUNCHER = "sa.urtv.home";
    /** 4.3.3 «إضافات تلفزيونك»: updated with the others where it is installed, before the launcher */
    public static final String EXTRAS = "sa.urtv.extras";

    private UpdateOrder() { }

    /**
     * Does this app count for «على إصدارات مختلفة»? A missing app (-1) never does. Rescue and the add-on only on apk-latest: a test release may lack their
     * files (R-288: then the update skips them), and a warning that no update can clear would stay for ever.
     */
    public static boolean eligible(String base, String pkg, long installed) {
        return installed >= 0 && (UpdateRules.isRequired(pkg) || UpdateRules.BASE.equals(base));
    }

    /** the installed apps older than the release's build, in install order: an app that is already current is not downloaded again */
    public static List<String> pending(Map<String, Long> installed, long target) {
        List<String> older = new ArrayList<>();
        for (Map.Entry<String, Long> app : installed.entrySet()) {
            if (app.getValue() < target) older.add(app.getKey());
        }
        return order(older);
    }

    /** R-1553: some of our apps have this build and these have not: what is left of an update. Every one older: a new release, nothing is «left». */
    public static List<String> left(Map<String, Long> installed, long target) {
        List<String> older = pending(installed, target);
        return older.size() < installed.size() ? older : new ArrayList<>();
    }

    /** R-1586: one of our apps has exactly this build (not one that is newer) */
    public static boolean has(Map<String, Long> installed, long build) { return installed.containsValue(build); }

    /** 4.3.9: our apps are not all of one build (an update stopped in the middle): the update screen says so */
    public static boolean buildsDiffer(String base, long home, long saver, long rescue, long extras) {
        return home >= 0 && ((saver >= 0 && saver != home) || (eligible(base, RESCUE, rescue) && rescue != home) || (eligible(base, EXTRAS, extras) && extras != home));
    }

    public static List<String> order(Collection<String> packages) {
        List<String> out = new ArrayList<>();
        if (packages == null) return out;
        if (packages.contains(SAVER)) out.add(SAVER);
        if (packages.contains(EXTRAS)) out.add(EXTRAS);
        if (packages.contains(RESCUE)) out.add(RESCUE);
        if (packages.contains(LAUNCHER)) out.add(LAUNCHER);
        return out;
    }

    /** The step is the launcher's: the process that runs the update is replaced by it. */
    public static boolean replacesUs(String pkg) { return LAUNCHER.equals(pkg); }

    /** an app's name for a person */
    public static String name(String pkg) {
        return SAVER.equals(pkg) ? "شاشة التوقف" : EXTRAS.equals(pkg) ? "إضافات تلفزيونك" : RESCUE.equals(pkg) ? "تطبيق الإنقاذ" : "الشاشة الرئيسية";
    }

    /** The step's name on the screen. */
    public static String label(String step) {
        if (SAVER.equals(step)) return "تحديث شاشة التوقف";
        if (RESCUE.equals(step)) return "تحديث تطبيق الإنقاذ";
        if (LAUNCHER.equals(step)) return "تحديث الواجهة الرئيسية";
        if (EXTRAS.equals(step)) return "تحديث إضافات تلفزيونك";
        return "التحقق من الملفات";
    }
}
