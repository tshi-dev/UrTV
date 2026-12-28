package sa.urtv.home.setup;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 4.4 «إنقاذ تلفزيونك» (UrTV Rescue, android/rescue): what «رجّع التلفزيون كما كان» sends over the TV's own adb, decided here with no Android in it (tests/RescuePlanRun.java).
 * Every package that is off now AND is ours to turn on: what our setup's ledger says it turned off (the home answers it, when the home is still there), and in any
 * case the stock home's helpers; Home given to the TV's own home that answers: Google's, else its maker's (R-1526). Where none of the TV's own answers, Google's homes and the setup wizard
 * are turned on whoever turned them off; where one does, a home its maker had off stays off (R-1527). Also our accessibility entries out of the TV's list; the Home key. Never a removal, never a disable.
 */
final class RescuePlan {
    private RescuePlan() { }

    // the same names as SetupEngine's (written here: the rescue app is built without the engine; tests/rescue_test.py keeps them equal)
    static final String LAUNCHERX = "com.google.android.apps.tv.launcherx", LAUNCHERX_HOME = LAUNCHERX + "/.home.HomeActivity";
    static final String TVLAUNCHER = "com.google.android.tvlauncher", TVLAUNCHER_HOME = TVLAUNCHER + "/.MainActivity";
    static final String WRAITH = "com.google.android.tungsten.setupwraith";

    /** the TV's own homes and the setup wizard: turned on when they are off (a TV with them off may not start), unless another home of the TV's own answers: then the maker had them off */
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
        for (String k : sa.urtv.home.StockHome.known()) {   // Google's three, then the makers' (R-1581)
            if (installed.contains(k)) return k.startsWith("com.google.") ? null : first;   // it is here, perhaps off: the plan turns it on
            if (first == null && image.contains(k)) first = k;
        }
        return first;
    }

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

    /** R-1582: the line about our own screen only where it is on ({@code net}: read back) */
    static String notSeen(boolean net) { return net ? NOT_SEEN : NOT_SEEN.replace("خلّينا شاشة إنقاذ تلفزيونك شغّالة احتياطاً، ولا تحذف شي.", "لا تحذف شي."); }

    static final String BACK = "cmd package install-existing --user 0 ";

    /**
     * {@code installed}, {@code off}: the TV's package lists (null: the TV did not say: nothing is planned); {@code ledger}: what our setup turned off (null when the home
     * did not answer); {@code a11y}: enabled_accessibility_services as the TV says it ("" or "null": none). {@code homes}: the TV's own homes that answer ({@link #own}), asked after
     * {@link #first} was sent; null or "": none, or the TV did not say.
     */
    static Plan plan(Set<String> installed, Set<String> off, List<String> ledger, String a11y, String homes) {
        Plan p = new Plan();
        if (installed == null || off == null) return p;
        Set<String> want = new LinkedHashSet<>();
        String home = home(installed, ledger, homes);
        for (String s : ALWAYS) if (!left(s, home, installed, homes)) want.add(s);
        for (String s : SetupLists.HOME_HELPERS) want.add(s);
        if (ledger != null) want.addAll(ledger);
        for (String pkg : want) {
            if (pkg == null || !pkg.matches("[A-Za-z0-9_.]+") || !off.contains(pkg)) continue;
            p.commands.add("pm enable " + pkg);
            p.enabled.add(pkg);
        }
        if (!home.isEmpty()) {
            String pkg = home, stock = home.equals(LAUNCHERX) ? LAUNCHERX_HOME : home.equals(TVLAUNCHER) ? TVLAUNCHER_HOME : RescueHome.component(homes, home);
            if (stock.contains("$")) stock = "'" + stock + "'";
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

    static Plan plan(Set<String> installed, Set<String> off, List<String> ledger, String a11y) { return plan(installed, off, ledger, a11y, null); }

    /** what our setup turned off comes back before the TV is asked which homes answer: one of them may be the maker's own home */
    static List<String> first(Set<String> off, List<String> ledger) {
        List<String> out = new ArrayList<>();
        if (off != null && ledger != null) for (String p : ledger) if (p.matches("[A-Za-z0-9_.]+") && off.contains(p)) out.add("pm enable " + p);
        return out;
    }

    /** the homes of the HOMES answer that are the TV's own: in its system image ({@code image}; null: the TV did not say, so none is known), and not Android's bare stand-in */
    static String own(String homes, Set<String> image) {
        StringBuilder b = new StringBuilder();
        if (homes != null && image != null) for (String l : homes.replace("\r", "").split("\n")) {
            int i = l.indexOf('/');
            if (i > 0 && image.contains(l.substring(0, i).trim()) && !l.trim().matches(".*/([A-Za-z0-9_.]*\\.)?FallbackHome")) b.append(l.trim()).append('\n');
        }
        return b.toString();
    }

    /** the TV's own home that gets Home, "" when it is not known: Google's where it answers or we turned it off, else the one that answers (R-1581: a Google home that is on and answers nothing is not taken before it); none answers: Google's, as it is */
    private static String home(Set<String> installed, List<String> ledger, String homes) {
        List<String> on = RescueHome.packages(homes);
        String answers = RescueHome.stockHome(on);
        for (String g : new String[] {LAUNCHERX, TVLAUNCHER})
            if (installed.contains(g) && (answers == null || on.contains(g) || ledger != null && ledger.contains(g))) return g;
        return answers == null ? "" : answers;
    }

    /** one of ALWAYS that its maker had off: another home of the TV's own answers. The wizard belongs to Google's first home: it comes back with it, for a computer may have turned it off (HomeSwitch does the same) */
    private static boolean left(String pkg, String home, Set<String> installed, String homes) {
        if (RescueHome.stockHome(RescueHome.packages(homes)) == null || pkg.equals(home)) return false;
        return !pkg.equals(WRAITH) || !home.equals(installed.contains(LAUNCHERX) ? LAUNCHERX : TVLAUNCHER);
    }

    /**
     * 4.4 the owner (R-471, tester step 93): the rescue never changes the screensaver. It does not know what the TV had before our setup (only the home
     * recorded that, for «تراجع»), and the system's default dream is not always one this TV runs (#42): ours stays, and the person is told where to change it.
     * {@code comps}: screensaver_components as the TV says it.
     */
    static boolean keepsOurSaver(String comps) { return comps != null && comps.contains(SAVER + "/"); }
    static final String SAVER = "sa.urtv.screensaver";
    static final String SAVER_KEPT = "شاشة التوقف بقيت شاشة UrTV.\nتغيّرها من إعدادات التلفزيون ← شاشة التوقف.";

    /**
     * #89: a TV set up from a computer keeps its record there (optimize/run/), so the home answers an empty ledger, and what was turned off stays off. How many apps of our own
     * lists are off now with nobody to say who turned them off: 0 when there is a ledger, when the home did not answer (that has its own words), or when none is off.
     */
    static int unknownOff(List<String> ledger, Set<String> off) {
        if (ledger == null || !ledger.isEmpty() || off == null) return 0;
        int n = 0;
        for (String s : SetupLists.SAFE) if (off.contains(s)) n++;
        return n;
    }
    static final String NO_RECORD = "ما عندنا سجل باللي أوقفه الإعداد، وفيه تطبيقات من قائمتنا موقوفة للحين. إذا جهّزت تلفزيونك من كمبيوتر رجّعها منه، أو شغّلها من إعدادات التلفزيون ← التطبيقات.";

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
