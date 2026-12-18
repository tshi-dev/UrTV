package sa.urtv.home.phone;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/** «تحديث تلفزيوني», the order: the screensaver app first, the launcher last (its process dies when it is replaced). Anything else is not ours and is dropped. */
public final class UpdateOrder {
    public static final String SAVER = "sa.urtv.screensaver", RESCUE = "sa.urtv.rescue", LAUNCHER = "sa.urtv.home";

    private UpdateOrder() { }

    /** Only apk-latest publishes Rescue. A missing app (-1) is never an update candidate. */
    public static boolean eligible(String base, String pkg, long installed) {
        return installed >= 0 && (!RESCUE.equals(pkg) || UpdateRules.BASE.equals(base));
    }

    public static List<String> pending(Map<String, Long> installed, long target) {
        List<String> older = new ArrayList<>();
        for (Map.Entry<String, Long> app : installed.entrySet()) {
            if (app.getValue() < target) older.add(app.getKey());
        }
        return order(older);
    }

    public static boolean buildsDiffer(String base, long home, long saver, long rescue) {
        return home >= 0 && ((saver >= 0 && saver != home) || (eligible(base, RESCUE, rescue) && rescue != home));
    }

    public static List<String> order(Collection<String> packages) {
        List<String> out = new ArrayList<>();
        if (packages == null) return out;
        if (packages.contains(SAVER)) out.add(SAVER);
        if (packages.contains(RESCUE)) out.add(RESCUE);
        if (packages.contains(LAUNCHER)) out.add(LAUNCHER);
        return out;
    }

    /** The step is the launcher's: the process that runs the update is replaced by it. */
    public static boolean replacesUs(String pkg) { return LAUNCHER.equals(pkg); }

    /** The step's name on the screen. */
    public static String label(String step) {
        if (SAVER.equals(step)) return "تحديث تطبيق الحافظة";
        if (RESCUE.equals(step)) return "تحديث تطبيق الإنقاذ";
        if (LAUNCHER.equals(step)) return "تحديث الواجهة الرئيسية";
        return "التحقق من الملفات";
    }
}
