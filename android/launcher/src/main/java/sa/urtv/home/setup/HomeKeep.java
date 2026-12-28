package sa.urtv.home.setup;

/**
 * R-560: TVs that keep their own home (optimize/lists/home-keep.txt, SetupLists.HOME_KEEP): no home switch, and the stock home is never turned off;
 * UrTV runs from its «تلفزيونك» tile. The TCL «Percee TV» OTT box (Android 8.0, report rows 765 and 846) was the first of them and is not on the list any more (R-1034): its freeze was
 * most likely our own of Android 8.0, and the remote's trial (HomeTrial) gives TCL's home back by itself where the remote stops. optimize/install.sh launcher reads the same list with the same rule. No Android in here: tests/HomeKeepRun.java.
 */
final class HomeKeep {
    private HomeKeep() { }

    /** what the TV says of itself, in PROPS' order (optimize/install.sh home-keep and disable.sh send the same command, to the letter: tests/home_keep_test.py) */
    static final String PROPS = "getprop ro.product.device; echo '|'; getprop ro.build.version.sdk; echo '|'; getprop ro.build.id; echo '|'; getprop ro.product.manufacturer; echo '|'; "
        + "getprop ro.product.brand; echo '|'; getprop ro.product.model; echo '|'; getprop ro.board.platform; echo '|'; getprop ro.CVT_EN_COMMON_HOME_INTENT";

    /** the TVs whose firmware was tested with apps turned off (optimize/lists/tested-tvs.txt); on every other TV 4.4 turns no TV app off. Not final: the tests' TVs are tested ones */
    static String[] tested = SetupLists.TESTED_TVS;

    /** Does this TV (its ro.product.device, SDK and ro.build.id) match an entry «device@sdk@build-id start»? All three must match; a blank value never does. */
    static boolean listed(String[] entries, String device, int sdk, String buildId) {
        return listed(entries, new String[] {device, String.valueOf(sdk), buildId}, null);
    }

    /**
     * The same, and the other kind of entry, «key=value» joined with «+» (all must match, any case, «_» is a space): maker (ro.product.manufacturer or brand),
     * device, sdk, board (ro.board.platform), cvte (ro.CVT_EN_COMMON_HOME_INTENT): equal; model (ro.product.model): its start; app: a package on the TV
     * ({@code installed}). A key that is not known, a blank value or a TV that did not say never matches.
     */
    static boolean listed(String[] entries, String[] props, java.util.Set<String> installed) {
        if (entries == null || props == null || props.length < 3) return false;
        String d = at(props, 0), sdk = at(props, 1), b = at(props, 2);
        for (String e : entries) {
            if (e == null) continue;
            if (e.indexOf('=') > 0) { if (rule(e, props, installed)) return true; continue; }
            String[] f = e.split("@", -1);
            if (f.length != 3 || f[0].isEmpty() || f[2].isEmpty() || d.isEmpty() || b.isEmpty() || !sdk.matches("[1-9][0-9]{0,3}")) continue;
            if (f[0].equals(d) && f[1].equals(sdk) && b.startsWith(f[2])) return true;
        }
        return false;
    }

    private static boolean rule(String e, String[] props, java.util.Set<String> installed) {
        for (String part : e.split("\\+", -1)) {
            int eq = part.indexOf('=');
            if (eq <= 0 || eq == part.length() - 1) return false;
            String key = part.substring(0, eq), want = part.substring(eq + 1).replace('_', ' ').toLowerCase(java.util.Locale.ROOT);
            boolean ok;
            switch (key) {
                case "maker": ok = want.equals(low(props, 3)) || want.equals(low(props, 4)); break;
                case "device": ok = want.equals(low(props, 0).replace('_', ' ')); break;
                case "sdk": ok = want.equals(low(props, 1)); break;
                case "model": ok = low(props, 5).replace('_', ' ').startsWith(want); break;
                case "board": ok = want.equals(low(props, 6).replace('_', ' ')); break;
                case "cvte": ok = want.equals(low(props, 7)); break;
                case "app": ok = installed != null && installed.contains(part.substring(eq + 1)); break;
                default: ok = false;
            }
            if (!ok) return false;
        }
        return true;
    }

    private static String at(String[] a, int i) { return i < a.length && a[i] != null ? a[i].trim() : ""; }
    private static String low(String[] a, int i) { return at(a, i).toLowerCase(java.util.Locale.ROOT); }

    /** PROPS' answer as its values; null when the TV did not say */
    static String[] props(String answer) {
        String[] p = (answer == null ? "" : answer).replace("\r", "").split("\\|", -1);
        return p.length < 3 ? null : p;
    }

    /** the one line the setup says on such a TV (and the person sees on the setup screen) */
    static final String LINE = "هذا التلفزيون (ريموته أو تشغيله) ما يضبط إلا مع شاشته الأصلية، فخلّيناها هي الرئيسية. افتح تلفزيونك من أيقونته في صف التطبيقات.";

    /** 4.4: such a TV where ours was the home already: it stays so */
    static final String OURS_STAYS = "تلفزيونك هو الشاشة الرئيسية في هذا التلفزيون من قبل ويشتغل، فتركناه كما هو.";

    /** 4.4: the list steps on a TV whose firmware was not tested: nothing is turned off */
    static final String NOT_TESTED = "ما أوقفنا أي تطبيق في هذا التلفزيون: ما جرّبنا نظامه بعد، وبعض التطبيقات يحتاجها الريموت أو المداخل.";

    /** the same, for the step «تخلّص من واجهة المصنع» */
    static final String NO_FACTORY = "ما نعطّل واجهة المصنع في هذا التلفزيون: ما جرّبنا نظامه بعد، وتعطيلها في بعض التلفزيونات يوقف الريموت أو التشغيل. ما تغيّر شي.";
}
