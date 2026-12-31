package sa.urtv.home.setup;

/**
 * 4.4 (R-673): where «تصحيح USB» is turned on, for THIS TV only: its maker's name and the menu its Android has (the paths of SetupActivity.DEV_HELP, which still lists them all).
 * A maker we do not know gets the general way. No Android in here (tests/DevWayRun.java).
 */
final class DevWay {
    private DevWay() { }

    static final String TCL = "TCL", XIAOMI = "شاومي", SONY = "سوني", SKYWORTH = "سكاي ورث";
    /** the build number in System → About (Google TV), and in Device Preferences → About (Android TV before it) */
    static final String[] NEW = {"الإعدادات، ثم النظام، ثم حول", "اضغط على إصدار نظام Android TV 7 مرات", "ارجع خطوة، وافتح خيارات المطوّر وشغّل تصحيح USB"};
    static final String[] OLD = {"الإعدادات، ثم تفضيلات الجهاز، ثم حول", "اضغط على Build 7 مرات", "ارجع خطوة، وافتح خيارات المطوّر وشغّل تصحيح USB"};

    /** the maker as the person says it, from ro.product.manufacturer and ro.product.brand; empty when it is none of the four */
    static String maker(String manufacturer, String brand) {
        for (String s : new String[] {manufacturer, brand}) {
            String m = s == null ? "" : s.trim().toLowerCase(java.util.Locale.ROOT);
            if (m.equals("tcl") || m.startsWith("tcl ")) return TCL;
            if (m.equals("xiaomi") || m.equals("redmi") || m.equals("mi")) return XIAOMI;
            if (m.equals("sony")) return SONY;
            if (m.startsWith("skyworth")) return SKYWORTH;
        }
        return "";
    }

    /** the three steps: TCL and Sony have the new menu since Android 11, every TV with Google TV's home or Android 12 has it, the others the old one */
    static String[] steps(String maker, int sdk, boolean googleTv) { return system(maker, sdk, googleTv) ? NEW : OLD; }

    /** its Developer options are under «النظام», not under «تفضيلات الجهاز» */
    static boolean system(String maker, int sdk, boolean googleTv) {
        return googleTv || sdk >= 31 || sdk >= 30 && (maker.equals(TCL) || maker.equals(SONY));
    }
}
