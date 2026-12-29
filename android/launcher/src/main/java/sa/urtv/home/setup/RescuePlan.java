package sa.urtv.home.setup;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 4.4 «إنقاذ تلفزيونك» (UrTV Rescue, android/rescue): what «رجّع التلفزيون كما كان» sends over the TV's own adb, decided here with no Android in it (tests/RescuePlanRun.java).
 * Every package that is off now AND is ours to turn on: what our setup's ledger says it turned off (the home answers it, when the home is still there), and in any
 * case the TV's own homes, the setup wizard and the stock home's helpers (never the TV's own choices otherwise); Home given to the stock home (launcherx, else
 * tvlauncher, else nothing named); our accessibility entries out of the TV's list; the Home key. Never a removal, never a disable.
 */
final class RescuePlan {
    private RescuePlan() { }

    // the same names as SetupEngine's (written here: the rescue app is built without the engine; tests/rescue_test.py keeps them equal)
    static final String LAUNCHERX = "com.google.android.apps.tv.launcherx", LAUNCHERX_HOME = LAUNCHERX + "/.home.HomeActivity";
    static final String TVLAUNCHER = "com.google.android.tvlauncher", TVLAUNCHER_HOME = TVLAUNCHER + "/.MainActivity";
    static final String WRAITH = "com.google.android.tungsten.setupwraith";

    /** the TV's own homes and the setup wizard: always turned on when they are off (a TV with them off may not start) */
    static final String[] ALWAYS = {
        LAUNCHERX, TVLAUNCHER, WRAITH, "com.google.android.leanbacklauncher",
    };

    /** what was done, in plain words, and the commands */
    static final class Plan {
        final List<String> commands = new ArrayList<>();
        final List<String> enabled = new ArrayList<>();
        String home = "";
        boolean a11yChanged;
    }

    /**
     * R-1444: the TV's own home was removed for the user (a computer's «pm uninstall --user 0»): which one stands in the system image ({@code image}) and comes back first, by {@link #BACK}. Only
     * where no home of the TV answers ({@code homes}: RescueHome.HOMES). null: nothing to bring back, or the TV did not say.
     */
    static String missing(Set<String> installed, Set<String> image, String homes) {
        if (installed == null || image == null || RescueHome.stockHomeOn(RescueHome.packages(homes))) return null;
        String first = null;
        for (String k : new String[] {LAUNCHERX, TVLAUNCHER, "com.google.android.leanbacklauncher"}) {
            if (installed.contains(k)) return null;   // it is here, perhaps off: the plan turns it on
            if (first == null && image.contains(k)) first = k;
        }
        return first;
    }

    /** R-1495: the TV's own home ends and Android starts it again without end, so no other screen comes up: Home goes to this app's own screen (turned on before). The Home key: Android asks anew */
    static final String[] HOLD = {"cmd role add-role-holder --user 0 android.app.role.HOME " + RescueHome.PKG, "cmd package set-home-activity --user 0 '" + RescueHome.ALIAS + "'", "input keyevent KEYCODE_HOME"};

    /** R-1384: who holds Home and what is on the screen, read after the plan was sent */
    static final String LOOK = "cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN; echo ON_SCREEN; "
        + "dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity'; echo END_OF_LOOK";

    /** the TV's own home is on ({@code off}: the TV's turned-off packages, null: not said), holds Home and is on the screen ({@code look}: the answer to LOOK). Anything not said: no */
    static boolean opened(String pkg, Set<String> off, String look) {
        if (pkg == null || pkg.isEmpty() || off == null || off.contains(pkg) || look == null || !look.contains("END_OF_LOOK")) return false;
        int i = look.indexOf("ON_SCREEN");
        return i > 0 && ("\n" + look.substring(0, i).replace("\r", "")).contains("\n" + pkg + "/") && look.substring(i).contains(" " + pkg + "/");
    }

    static final String NOT_SEEN = "أرسلنا الأوامر، بس ما شفنا الشاشة الأصلية تفتح.\nخلّينا شاشة إنقاذ تلفزيونك شغّالة احتياطاً، ولا تحذف شي.\nاضغط الزر مرة ثانية.";

    static final String BACK = "cmd package install-existing --user 0 ";

    /**
     * {@code installed}, {@code off}: the TV's package lists (null: the TV did not say: nothing is planned); {@code ledger}: what our setup turned off (null when the home
     * did not answer); {@code a11y}: enabled_accessibility_services as the TV says it ("" or "null": none).
     */
    static Plan plan(Set<String> installed, Set<String> off, List<String> ledger, String a11y) {
        Plan p = new Plan();
        if (installed == null || off == null) return p;
        Set<String> want = new LinkedHashSet<>();
        for (String s : ALWAYS) want.add(s);
        for (String s : SetupLists.HOME_HELPERS) want.add(s);
        if (ledger != null) want.addAll(ledger);
        for (String pkg : want) {
            if (pkg == null || !pkg.matches("[A-Za-z0-9_.]+") || !off.contains(pkg)) continue;
            p.commands.add("pm enable " + pkg);
            p.enabled.add(pkg);
        }
        String stock = installed.contains(LAUNCHERX) ? LAUNCHERX_HOME : installed.contains(TVLAUNCHER) ? TVLAUNCHER_HOME : "";
        if (!stock.isEmpty()) {
            String pkg = stock.substring(0, stock.indexOf('/'));
            p.commands.add("cmd role add-role-holder --user 0 android.app.role.HOME " + pkg);
            p.commands.add("cmd package set-home-activity --user 0 " + stock);
            p.home = pkg;
        }
        String rest = WatchList.without(a11y, sa.urtv.home.ExtrasWords.SERVICE);
        String before = a11y == null || a11y.trim().equals("null") ? "" : a11y.trim();
        if (!rest.equals(before) && rest.matches("[A-Za-z0-9_.$/:]*")) {
            p.commands.add(rest.isEmpty() ? "settings delete secure enabled_accessibility_services" : "settings put secure enabled_accessibility_services '" + rest + "'");
            p.a11yChanged = true;
        }
        p.commands.add("input keyevent KEYCODE_HOME");
        return p;
    }

    /**
     * 4.4 the owner (R-471, tester step 93): the rescue never changes the screensaver. It does not know what the TV had before our setup (only the home
     * recorded that, for «تراجع»), and the system's default dream is not always one this TV runs (#42): ours stays, and the person is told where to change it.
     * {@code comps}: screensaver_components as the TV says it.
     */
    static boolean keepsOurSaver(String comps) { return comps != null && comps.contains(SAVER + "/"); }
    static final String SAVER = "sa.urtv.screensaver";
    static final String SAVER_KEPT = "شاشة التوقف بقيت شاشة UrTV.\nتغيّرها من إعدادات التلفزيون ← شاشة التوقف.";

    /** a «pm list packages…; echo END_OF_LIST» answer: the names, or null when the end marker is missing (the TV did not say: never «nothing») */
    static Set<String> packages(String out) {
        if (out == null || !out.contains("END_OF_LIST")) return null;
        Set<String> s = new LinkedHashSet<>();
        for (String l : out.replace("\r", "").split("\n")) if (l.startsWith("package:")) s.add(l.substring(8).trim());
        return s;
    }

    /** the ledger's package names (disabled-by-us.txt and community-applied.txt as the home sends them: one per line) */
    static List<String> ledger(String text) {
        if (text == null) return null;
        List<String> out = new ArrayList<>();
        for (String l : text.split("\n")) { l = l.trim(); if (l.matches("[A-Za-z0-9_.]+")) out.add(l); }
        return out;
    }
}
