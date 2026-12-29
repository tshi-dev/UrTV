package sa.urtv.screensaver.games.link;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The words the team's phones point at before one of them is opened (no Android, tests/LinkRulesTest.java). Pointing opens nothing: a phone opens the word it points at, at once (`agree` false)
 * or when every phone of the team that is awake points at the same one.
 */
public final class LinkPicks {
    private final Map<Integer, Integer> at = new TreeMap<>();
    public void clear() { at.clear(); }
    /** `seat` points at `cell`; the same word again takes the finger away */
    public void point(int seat, int cell) { Integer was = at.get(seat); if (was != null && was == cell) at.remove(seat); else at.put(seat, cell); }
    public void leave(int seat) { at.remove(seat); }
    public int of(int seat) { Integer c = at.get(seat); return c == null ? -1 : c; }
    /** who points at `cell`, the lowest seat first */
    public List<Integer> on(int cell) { List<Integer> r = new ArrayList<>(); for (Map.Entry<Integer, Integer> e : at.entrySet()) if (e.getValue() == cell) r.add(e.getKey()); return r; }
    /** whose finger is still missing on the word of `seat`, among the phones that are `here` */
    public List<Integer> missing(int seat, List<Integer> here) { List<Integer> r = new ArrayList<>(); int c = of(seat); for (int s : here) if (s != seat && of(s) != c) r.add(s); return r; }
    public boolean opens(int seat, List<Integer> here, boolean agree) { return of(seat) >= 0 && (!agree || missing(seat, here).isEmpty()); }
}
