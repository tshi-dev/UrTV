package sa.urtv.home.setup;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * R-1446: which home of its own this TV has, and whether it is there, off, or removed for the user: written at each start of our home (SetupHook.lookLost) and said in every report. From
 * Android 14 on Android hides from an app what was removed for its user, so «removed» is: we saw it here (or our switch wrote it down), and it is gone. No Android in here (tests/NoStockRun.java).
 */
final class StockState {
    private StockState() { }

    /** "package word", and " package removed" after it where another one than the first was taken off; "": none known. Only on this TV; the reports get {@link #reportLine} */
    static final String FILE = "stock-home.txt";
    static final String THERE = "there", OFF = "off", REMOVED = "removed";

    /** {@code was}: the home this TV had by our last look, or by our switch ("": none); {@code here}: the TV's own apps, off ones too; {@code off}: which of them are off */
    static String of(String was, Set<String> here, Set<String> off, String[] known) {
        Set<String> all = new LinkedHashSet<>();
        if (!was.isEmpty()) all.add(was);
        all.addAll(Arrays.asList(known));
        String on = "", shut = "", gone = was.isEmpty() || here.contains(was) ? "" : was + " " + REMOVED;
        for (String k : all) if (here.contains(k)) { if (off.contains(k)) { if (shut.isEmpty()) shut = k; } else if (on.isEmpty()) on = k; }
        String now = !on.isEmpty() ? on + " " + THERE : !shut.isEmpty() ? shut + " " + OFF : "";
        return now.isEmpty() ? gone : gone.isEmpty() ? now : now + " " + gone;
    }

    /** the home a line speaks of for the next look: the removed one is not forgotten while it is away */
    static String was(String line) {
        String[] w = words(line);
        return w.length == 4 ? w[2] : w.length == 2 ? w[0] : "";
    }

    /** the last look; before the first one: the home our switch wrote down ({@code journal}: home-switch.json); "": neither */
    static String last(String line, String journal) {
        if (words(line).length > 0) return line.trim();
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"stock\": \"([A-Za-z0-9_.]+)/").matcher(journal == null ? "" : journal);
        return m.find() ? m.group(1) + " " + THERE : "";
    }

    /** this TV has no home of its own any more, and we know which one it had */
    static boolean gone(String line) { String[] w = words(line); return w.length == 2 && REMOVED.equals(w[1]); }

    private static String[] words(String line) {
        String l = line == null ? "" : line.trim();
        return l.matches("[A-Za-z0-9_.]+ (there|off|removed)( [A-Za-z0-9_.]+ removed)?") ? l.split(" ") : new String[0];
    }

    /** the reports' line: a known home by its package, a maker's own that we do not know by two words, and one fixed word */
    static String reportLine(String line) {
        if (line == null) return "- Stock home: not looked yet";
        String[] w = words(line);
        if (w.length == 0) return "- Stock home: none known";
        return "- Stock home: " + name(w[0]) + ", " + w[1] + (w.length == 4 ? "; " + name(w[2]) + ", " + w[3] : "");
    }

    private static String name(String pkg) { return Arrays.asList(sa.urtv.home.StockHome.known()).contains(pkg) ? pkg : "the maker's own"; }
}
