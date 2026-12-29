package sa.urtv.home.setup;

/**
 * 4.4 (R7, a user: «I deleted the app and the screen went black»): a TV whose stock home our setup turned off has no home at all once UrTV is removed (from the
 * TV's Settings, past our own warning). The rescue app («إنقاذ تلفزيونك», sa.urtv.rescue) carries a HOME activity-alias that is OFF in its manifest, so it never
 * competes with any home. It is armed (turned on) in the same adb batch that turns the stock home off, and read back before the stock home goes; it is disarmed
 * once the stock home was seen in front, and seen again a moment later, over adb (HomeSwitch here, RescueActivity in the rescue app). With it armed and UrTV gone, the TV opens the rescue's small screen
 * by itself: «رجّع واجهة المصنع», the TV's settings with the way to turn the stock home on by hand, and the TV's apps. No broadcast or running process is needed.
 * Shared with the rescue app (android/rescue/build.gradle copies it). No Android in here (tests/RescueHomeRun.java).
 */
final class RescueHome {
    private RescueHome() { }

    static final String PKG = "sa.urtv.rescue";
    /** the alias's class: sa.urtv.home.setup.RescueHome inside the rescue app (android/rescue/src/main/AndroidManifest.xml) */
    static final String ALIAS_CLASS = "sa.urtv.home.setup.RescueHome";
    static final String ALIAS = PKG + "/" + ALIAS_CLASS;
    /** R-1477: Android refuses its shell «pm enable» of one part of an app, so the rescue turns its own alias on and off: RescueHomeReceiver, which only the shell may call */
    static final String ON = PKG + ".HOME_ON", OFF = PKG + ".HOME_OFF";
    private static final String TELL = "am broadcast -n " + PKG + "/sa.urtv.home.setup.RescueHomeReceiver --user 0 --include-stopped-packages -a ";
    static final String ARM = TELL + ON + " 2> /dev/null";
    static final String DISARM = TELL + OFF + " 2> /dev/null";
    /** the TV's enabled homes, one component a line (disabled packages and components are left out by Android) */
    static final String HOMES = "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME 2> /dev/null";

    /** HOME answerers that are not a stock home (the same as SettingsKey.NOT_A_STOCK_HOME, and Settings' FallbackHome) */
    static final String[] NOT_A_STOCK_HOME = {
        "com.google.android.tungsten.setupwraith", "com.android.tv.settings", "com.android.settings", "com.android.provision", "com.android.sdksetup",   // the last two: Android's first-run helpers (R-764)
    };

    static final String NEED = "تعطيل واجهة المصنع يحتاج تطبيق إنقاذ تلفزيونك مثبّتاً أولاً، حتى لا تبقى الشاشة سوداء لو حُذف UrTV يوماً. ثبّته من إعداد تلفزيوني ثم ارجع هنا. ما تغيّر شيء.";
    static final String NOT_ARMED = "ما قبل التلفزيون تجهيز إنقاذ تلفزيونك كشاشة احتياطية، فما عطّلنا واجهة المصنع. ما تغيّر شيء.";
    static final String NOT_NEEDED = "زر الرئيسية في هذا التلفزيون يفتح UrTV بدون تعطيل واجهة المصنع، فما نحتاج نعطّلها. تبقى شغّالة احتياطاً.";

    /** R-1486: who on this TV hears ARM. A rescue app from before it knows nothing of it, and Android says nothing when nobody hears */
    static final String HEARS = "cmd package query-receivers --brief -a " + ON + " 2> /dev/null";
    static final String OLD = "تطبيق إنقاذ تلفزيونك اللي على التلفزيون نسخته قديمة. حدّث UrTV من إعداداته، والتحديث يشمل تطبيق الإنقاذ، ثم ارجع هنا. ما تغيّر شيء.";

    /** the rescue on this TV is too old for ARM (the HEARS answer). A TV that says nothing at all: false, for ARM is read back anyway */
    static boolean old(String hearsText) { return hearsText != null && !hearsText.trim().isEmpty() && !hearsText.contains(PKG + "/"); }

    /** the rescue's alias answers Home now (the HOMES answer, read back after ARM) */
    static boolean armed(String homesText) {
        if (homesText == null) return false;
        for (String l : homesText.replace("\r", "").split("\n")) if (l.trim().startsWith(PKG + "/")) return true;
        return false;
    }

    /** which process a home runs in; another one a moment later: it ended and was started again, though it stands in front at every look */
    static String pid(String pkg) { return "pidof " + pkg; }

    /** R-1499: how often and how far apart pid() is asked when nothing is pressed: a home that dies at once lives some 50 ms, so more than half of the looks find no process at all */
    static final int LOOKS = 12, LOOK_MS = 400;

    /**
     * the answers to pid(), nobody pressing anything between them: it ends, and Android starts it again without end. Two processes are a suspicion only (R-1578: Android may end a home that
     * works once, for want of memory): after the second one was seen, a third, or none again, is the loop
     */
    static boolean ends(java.util.List<String> pids) {
        int at = second(pids);
        if (at >= 0) for (String p : pids.subList(at, pids.size())) if (!name(p).equals(name(pids.get(at)))) return true;
        return false;
    }

    /** one more look is needed: LOOKS of them, and after the second process as many again; never more than twice LOOKS */
    static boolean more(java.util.List<String> pids) {
        int at = second(pids);
        return !ends(pids) && pids.size() < LOOKS + (at < 0 ? 0 : at + 1);
    }

    private static String name(String pid) { return pid == null ? "" : pid.trim(); }

    /** where the second process was seen first, -1: there was none */
    private static int second(java.util.List<String> pids) {
        String first = "";
        for (int i = 0; i < pids.size(); i++) {
            String p = name(pids.get(i));
            if (first.isEmpty()) first = p;
            else if (!p.isEmpty() && !p.equals(first)) return i;
        }
        return -1;
    }

    /**
     * R-1499: such a home is ended for good and Home goes to the rescue's screen. The first two alone end nothing: Android keeps the screen of a home that dies in its onCreate and starts its
     * process again, whoever holds Home by then. «force-stop» takes that screen away (the same way «disable» does), turns nothing off and clears nothing; the Home key: Android asks anew.
     */
    static String[] hold(String pkg) {
        return new String[] {"cmd role add-role-holder --user 0 android.app.role.HOME " + PKG, "cmd package set-home-activity --user 0 '" + ALIAS + "'", "am force-stop " + pkg, "input keyevent KEYCODE_HOME"};
    }

    /** the home of this package as the HOMES answer names it, "" when it is not there */
    static String component(String homesText, String pkg) {
        if (homesText != null) for (String l : homesText.replace("\r", "").split("\n")) if (l.trim().startsWith(pkg + "/") && l.trim().matches("[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+")) return l.trim();
        return "";
    }

    /** the packages of the HOMES answer */
    static java.util.List<String> packages(String homesText) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (homesText == null) return out;
        for (String l : homesText.replace("\r", "").split("\n")) {
            String s = l.trim();
            if (s.matches("[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+")) out.add(s.substring(0, s.indexOf('/')));
        }
        return out;
    }

    /** a stock home answers Home: a package that is not ours (sa.urtv.*: the home and the rescue), not the setup wizard, not a settings app's fallback */
    static boolean stockHomeOn(Iterable<String> homePackages) { return stockHome(homePackages) != null; }

    /** the first such package, null for none */
    static String stockHome(Iterable<String> homePackages) {
        if (homePackages == null) return null;
        outer:
        for (String p : homePackages) {
            if (p == null || p.isEmpty() || p.startsWith("sa.urtv.")) continue;
            for (String n : NOT_A_STOCK_HOME) if (n.equals(p)) continue outer;
            return p;
        }
        return null;
    }
}
