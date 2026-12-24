package sa.urtv.screensaver;

import java.util.Map;
import java.util.TreeMap;

/**
 * 4.4 beta 4 (a user: «شريط الأسواق» turned off, the screensaver already on the screen kept showing the markets): a saved change that the running
 * page can take as it is, without being built again. Today one: the markets line (#mkbar=). Given the address the page was opened with and the
 * one the settings make now, the script that applies the difference to the page, or null when anything else differs too (the page is built again,
 * as before). The page's function answers true; an older page that has none answers false, and the dream builds it again. No Android in it
 * (tests/PagePushRun.java runs it).
 */
final class PagePush {
    private PagePush() {}

    static String script(String shown, String now) {
        if (shown == null || now == null || shown.equals(now)) return null;
        int a = shown.indexOf('#'), b = now.indexOf('#');
        if (a < 0 || b < 0 || !shown.substring(0, a).equals(now.substring(0, b))) return null;
        Map<String, String> x = params(shown.substring(a + 1)), y = params(now.substring(b + 1));
        String was = x.remove("mkbar"), is = y.remove("mkbar");
        if (!x.equals(y) || is == null || is.equals(was)) return null;
        if (!"on".equals(is) && !"off".equals(is)) return null;
        return "(window.urtvMkBar?urtvMkBar(" + "on".equals(is) + "):false)";
    }

    /** 4.5 «ختمة البيت»: this long after the last press on a part the page that shows its card is built again: two people marking their parts do not take it down at every press */
    static final long SETTLE_MS = 4_000;

    /** the screensaver's address: the khatma's words are in it only where one of the page's two cards shows them (never in the simple look), so a press on a part leaves every other page as it is */
    static String screen(String url) {
        Map<String, String> p = params(url.substring(url.indexOf('#') + 1));
        boolean shown = !p.containsKey("clean") && ("khatma".equals(p.get("panel")) || "khatma".equals(p.get("panel2")));
        return shown ? url : url.replaceAll("&khatma=[^&]*", "");
    }

    /** nothing but the khatma is another in the two addresses */
    static boolean khatmaOnly(String shown, String now) {
        if (shown == null || now == null || shown.equals(now)) return false;
        return shown.replaceAll("&khatma=[^&]*", "").equals(now.replaceAll("&khatma=[^&]*", ""));
    }

    private static Map<String, String> params(String frag) {
        Map<String, String> m = new TreeMap<>();
        for (String part : frag.split("&")) {
            if (part.isEmpty()) continue;
            int eq = part.indexOf('=');
            m.put(eq < 0 ? part : part.substring(0, eq), eq < 0 ? "" : part.substring(eq + 1));
        }
        return m;
    }
}
