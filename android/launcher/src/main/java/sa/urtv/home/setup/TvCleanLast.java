package sa.urtv.home.setup;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 4.6 «مثل آخر مرة» (no Android in here: tests/TvCleanRun.java): the apps the person picked to close the last time, and what the home's button does. They are names of apps on this TV only:
 * no backup, no move and no report carries them. R-1548: like the last time closes those of them that are open now, and never something else instead. R-1549: {@link #way}.
 */
public final class TvCleanLast {
    /** the last way: none yet; «الكل», really all (R-1681); the person's own picks */
    public enum Way { FIRST, ALL, PICKS }

    private TvCleanLast() { }

    static final String ALL = "all", PICKS = "picks";

    static String write(Collection<String> picks) { return String.join("\n", names(picks)); }

    static List<String> read(String kept) { return kept == null ? new ArrayList<>() : names(java.util.Arrays.asList(kept.split("\n"))); }

    private static List<String> names(Collection<String> of) {
        Set<String> l = new LinkedHashSet<>();
        for (String p : of) if (TvClean.name(p)) l.add(p);
        return new ArrayList<>(l);
    }

    /** those of the picks that would be closed now: open, and not playing (TvClean.Open has what plays apart) */
    static List<String> now(Collection<String> picks, Collection<String> open, Collection<String> asked) {
        List<String> l = new ArrayList<>();
        for (String p : picks) if (open.contains(p) || asked.contains(p)) l.add(p);
        return l;
    }

    /** what the home's button does: FIRST closes the open apps and leaves the keep list's, as the setup does, until the person has pressed «الكل» once */
    static Way way(String how) { return ALL.equals(how) ? Way.ALL : PICKS.equals(how) ? Way.PICKS : Way.FIRST; }
}
