package sa.urtv.home;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * For tests/market_room_test.py (R-1104): the remote over the wallet's and the currencies' pages. The places are the page's own (tests/markets_walk.tsv), the next
 * focus is Android's own rule (FocusFinder, as android.view has it), and MarketRules says what is done with it. The same walk without MarketRules must go wrong:
 * it is the fault the reviewer found.
 */
public final class MarketsWalkRun {
    static int failed;

    static void check(String name, boolean ok, Object detail) {
        System.out.println((ok ? "PASS " : "FAIL ") + name + (ok ? "" : "  -> " + detail));
        if (!ok) failed++;
    }

    static final int UP = 0, LEFT = 1, RIGHT = 2;
    static final int L = 0, T = 1, R = 2, B = 3;

    // ---- android.view.FocusFinder, for three directions
    static boolean candidate(int d, int[] s, int[] x) {
        if (d == UP) return (s[B] > x[B] || s[T] >= x[B]) && s[T] > x[T];
        if (d == LEFT) return (s[R] > x[R] || s[L] >= x[R]) && s[L] > x[L];
        return (s[L] < x[L] || s[R] <= x[L]) && s[R] < x[R];
    }
    static boolean beam(int d, int[] a, int[] b) { return d == UP ? b[R] > a[L] && b[L] < a[R] : b[B] > a[T] && b[T] < a[B]; }
    static boolean toward(int d, int[] s, int[] x) { return d == UP ? s[T] >= x[B] : d == LEFT ? s[L] >= x[R] : s[R] <= x[L]; }
    static int near(int d, int[] s, int[] x) { return Math.max(0, d == UP ? s[T] - x[B] : d == LEFT ? s[L] - x[R] : x[L] - s[R]); }
    static int far(int d, int[] s, int[] x) { return Math.max(1, d == UP ? s[T] - x[T] : d == LEFT ? s[L] - x[L] : x[R] - s[R]); }
    static long away(int d, int[] s, int[] x) {
        long major = near(d, s, x), minor = d == UP ? Math.abs((s[L] + (s[R] - s[L]) / 2) - (x[L] + (x[R] - x[L]) / 2)) : Math.abs((s[T] + (s[B] - s[T]) / 2) - (x[T] + (x[B] - x[T]) / 2));
        return 13 * major * major + minor * minor;
    }
    static boolean beamBeats(int d, int[] s, int[] a, int[] b) {
        if (beam(d, s, b) || !beam(d, s, a)) return false;
        return !toward(d, s, b) || d != UP || near(d, s, a) < far(d, s, b);
    }
    static int[] find(int d, int[] s, List<int[]> all) {
        int[] best = null;
        for (int[] x : all) {
            if (x == s || !candidate(d, s, x)) continue;
            if (best == null || beamBeats(d, s, x, best) || !beamBeats(d, s, best, x) && away(d, s, x) < away(d, s, best)) best = x;
        }
        return best;
    }

    static List<int[]> places(String s) {
        List<int[]> l = new ArrayList<>();
        for (String one : s.split(" ")) { String[] p = one.split(","); l.add(new int[] {Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3])}); }
        return l;
    }

    /** where an arrow goes: as the page does it, or as Android alone (the scroll looks in the page first, for up; then the whole window) */
    static int[] press(int d, int[] at, List<int[]> words, List<int[]> page, int own, boolean rule) {
        int[] in = find(d, at, page);
        if (rule) {
            int go = MarketRules.arrow(d == UP, in != null, in != null && at[T] < in[B] && in[T] < at[B], false);
            return go == MarketRules.WORD ? words.get(own) : go == MarketRules.STEP ? in : at;
        }
        if (d == UP && in != null) return in;
        List<int[]> all = new ArrayList<>(words);
        all.addAll(page);
        int[] to = find(d, at, all);
        return to == null ? at : to;
    }

    public static void main(String[] a) throws Exception {
        int pages = 0;
        for (String line : new String(Files.readAllBytes(Paths.get(a[0])), StandardCharsets.UTF_8).split("\n")) {
            if (line.isEmpty() || line.charAt(0) == '#') continue;
            String[] f = line.split("\t");
            String name = f[0] + " " + f[1] + " " + f[2] + ("3".equals(f[3]) ? " currencies" : " wallet");
            int own = "3".equals(f[3]) ? 2 : 1;
            List<int[]> words = places(f[4]), page = places(f[5]);
            pages++;
            String bad = "", old = "";
            for (int i = 0; i < page.size(); i++) {
                int[] from = page.get(i);
                if (from[B] - from[T] < 40) bad += "button " + i + " is " + (from[B] - from[T]) + " px high; ";
                for (int d = UP; d <= RIGHT; d++) for (boolean rule : new boolean[] {true, false}) {
                    int[] at = from;
                    int n = 0;
                    do at = press(d, at, words, page, own, rule); while (d == UP && !words.contains(at) && ++n < 12);
                    boolean ok = d == UP ? at == words.get(own) : !words.contains(at) && at[T] < from[B] && from[T] < at[B];
                    if (!ok && rule) bad += "button " + i + (d == UP ? " up" : d == LEFT ? " left" : " right") + "; ";
                    if (!ok && !rule) old += i + (d == UP ? "u " : d == LEFT ? "l " : "r ");
                }
            }
            check("R-1104 " + name + ": from every button up ends on its own word, and a side arrow stays in its row", bad.isEmpty(), bad);
            check("R-1104 " + name + ": and without the rule it goes wrong here (this walk sees the fault)", !old.isEmpty(), old);
        }
        check("both pages, two languages, two sizes of letters, two screens", pages == 16, pages);

        // the words: the arrow on, twice, then back; the wallet closed or open. {the word, the page}
        for (boolean closed : new boolean[] {false, true}) {
            int[] tab = {0, 2, 3};
            int at = 0, shown = 0;
            String went = "";
            for (int by : new int[] {1, 1, -1, -1}) {
                at += by;
                if (MarketRules.opens(tab[at], shown, false, closed && tab[at] == 2)) shown = tab[at];
                went += tab[at] + ":" + shown + " ";
            }
            check(closed ? "R-1104: a wallet behind the PIN is passed over: its word lights, the currencies are reached, no question" : "an open wallet comes as its word is reached",
                went.trim().equals(closed ? "2:0 3:3 2:3 0:0" : "2:2 3:3 2:2 0:0"), went);
        }
        check("the page drawn again opens nothing by itself", !MarketRules.opens(2, 0, true, false), "");
        System.exit(failed == 0 ? 0 : 1);
    }
}
