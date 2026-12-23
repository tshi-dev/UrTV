package sa.urtv.home;

import java.util.LinkedHashSet;
import java.util.Set;

/** For tests/clean_mode_test.py: CleanKeep on a plain JVM. One line per case. */
public final class CleanKeepRun {
    public static void main(String[] a) {
        System.out.println(CleanKeep.join(CleanKeep.parse(null)));                 // never set: the default
        System.out.println(CleanKeep.join(CleanKeep.parse("")));                   // set to nothing: nothing stays but the clock, the date, the apps and the settings
        System.out.println(CleanKeep.join(CleanKeep.parse("match,wifi,junk, weather,match")));   // unknown names go, order is the page's, no repeats
        Set<String> s = new LinkedHashSet<>();
        s.add("scenes"); s.add("weather");
        System.out.println(CleanKeep.join(s));
        for (String p : new String[] {"none", "line", "card", null}) System.out.println(CleanKeep.prayer(p));   // 4.3's own answers, and never set
        for (String p : new String[] {"below", "opposite", null}) System.out.println(CleanKeep.place(p));
        String at = CleanKeep.LINE; StringBuilder w = new StringBuilder(at);
        for (int d : new int[] {1, 1, -1}) w.append(' ').append(at = CleanKeep.step(CleanKeep.PRAYER_MODES, at, d, true));
        System.out.println(w + " | " + CleanKeep.step(CleanKeep.PRAYER_MODES, "card", 1, false) + " " + CleanKeep.step(CleanKeep.PRAYER_MODES, "none", -1, false));   // OK goes round, the arrows stop at the ends
        StringBuilder n = new StringBuilder();
        for (int x : new int[] {3, 5, 7, 4, 0}) n.append(n.length() > 0 ? " " : "").append(CleanKeep.apps(x));
        System.out.println(n);
        System.out.println(CleanKeep.join(CleanKeep.strict("match,weather")) + " " + CleanKeep.strict("weather,wifi") + " " + CleanKeep.join(CleanKeep.strict("")));
    }
}
