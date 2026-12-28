package sa.urtv.screensaver;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** For tests/games_plan_test.py: the characters chosen with the remote (GamePeople.cast, table, step), no Android. Prints PASS/FAIL lines. */
public final class GameFacesTest {
    static int failed = 0;
    static void check(String what, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + what); if (!ok) failed++; }
    static String[] slots(String... v) { String[] s = new String[12]; Arrays.fill(s, ""); System.arraycopy(v, 0, s, 0, v.length); return s; }
    static boolean once(int[][] v) { Set<Integer> in = new HashSet<>(); for (int[] s : v) for (int p : s) if (p < 0 || !in.add(GamePeople.who(p))) return false; return true; }

    public static void main(String[] a) {
        boolean same = true;
        for (int n = 1; n <= 10; n++) for (int each = 1; each <= 3; each++) {
            if (n * each > 28) continue;
            int[][] v = GamePeople.cast(null, n, each), w = GamePeople.cast(slots(), n, each);
            for (int i = 0; i < n; i++) for (int k = 0; k < each; k++) same &= v[i][k] == GamePeople.seat(i * each + k) && w[i][k] == v[i][k];
        }
        check("R-927: whoever does nothing keeps the character they were given, in every number of sides", same);
        int astro = GamePeople.index("raida"), noura = GamePeople.index("noura");
        int[][] v = GamePeople.cast(slots("raida.4"), 2, 3);
        check("R-927: the chosen one, with its skin, is the side's first character; everyone else stays", v[0][0] == GamePeople.look(astro, 4) && v[0][1] == 1 && v[0][2] == 2 && v[1][0] == 3 && once(v));
        v = GamePeople.cast(slots("", "noura"), 4, 1);
        check("R-927: somebody chose the one the list gave another: that side gets the next free one, nobody is there twice", v[1][0] == noura && v[0][0] == 0 && v[2][0] == 2 && once(v));
        v = GamePeople.cast(slots("noura", "noura.2", "junk", "saad.9"), 4, 1);
        check("R-927: the same one twice, or a word that is no character: the first keeps it, the rest are as if they chose nothing", v[0][0] == noura && GamePeople.who(v[1][0]) != noura && v[2][0] == 2 && once(v));
        int[] t = GamePeople.table(slots("computer", "qattu"), 2, 2);
        check("R-927: dominoes: the TV's players are never the one a person chose", t[0] == GamePeople.COMPUTER && t[1] == GamePeople.index("qattu") && t[2] != t[0] && t[2] != t[1] && t[3] != t[2] && t[3] != t[0] && t[3] != t[1]);
        t = GamePeople.table(null, 1, 3);
        check("R-927: ... and without a choice the table is as before", Arrays.equals(t, new int[] {0, GamePeople.bot(0), GamePeople.bot(1), GamePeople.bot(2)}));
        boolean reach = true; Set<Integer> seen = new HashSet<>(); java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>(); q.add(0); seen.add(0);
        while (!q.isEmpty()) { int at = q.poll(); for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) { int to = GamePeople.step(at, d[0], d[1]); reach &= to >= 0 && to < GamePeople.IDS.length; if (seen.add(to)) q.add(to); } }
        check("R-927: the arrows reach all 32 and never leave the page", reach && seen.size() == GamePeople.IDS.length && GamePeople.step(7, 1, 0) == 7 && GamePeople.step(8, -1, 0) == 8 && GamePeople.step(24, 0, 1) == 24);
        System.exit(failed == 0 ? 0 : 1);
    }
}
