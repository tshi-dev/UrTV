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
            if (n * each > 36) continue;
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
        check("R-927: the arrows reach all 52 and never leave the page", reach && seen.size() == GamePeople.IDS.length && GamePeople.IDS.length == 52 && GamePeople.step(7, 1, 0) == 7 && GamePeople.step(8, -1, 0) == 8 && GamePeople.step(48, 0, 1) == 48);
        check("R-1383: the last row is short: down from beside it goes to its last one, not past the animals to the skins", GamePeople.step(47, 0, 1) == 51 && GamePeople.step(41, 0, 1) == 49 && GamePeople.step(51, 0, 1) == 51);
        boolean seenRow = true; int top = 0; for (int i = 0; i < 52; i++) { top = GamePeople.top(i, top, 5); int r = i / GamePeople.COLS; seenRow &= r >= top && r < top + 5 && top >= 0 && top <= 2; }
        for (int i = 51; i >= 0; i--) { top = GamePeople.top(i, top, 5); int r = i / GamePeople.COLS; seenRow &= r >= top && r < top + 5; if (r > 0) seenRow &= r - 1 >= top; }
        check("R-1383: the row of the focus is always on the page, with the row before it, and the top is the top again", seenRow && top == 0 && GamePeople.top(0, 9, 5) == 0 && GamePeople.top(51, 0, 5) == 2 && GamePeople.top(16, 0, 5) == 0);
        String[] men = {"muhandis", "fannan", "chef", "doctor", "captain", "itfai", "sayyad", "mikaniki", "hakam", "mandoob", "muallim", "raid"}, women = {"muhandisa", "fannana", "chefa", "doctora", "captaina", "itfaiya", "sayyada", "mikanikiya", "hakama", "mandooba", "muallima", "raida"}; boolean couple = true;
        for (int i = 0; i < 12; i++) { int m = GamePeople.index(men[i]), w = GamePeople.index(women[i]); couple &= m >= 0 && w == m + 1 && m / GamePeople.COLS == w / GamePeople.COLS && m % 4 != 3 && GamePeople.gender(men[i]) == 1 && GamePeople.gender(women[i]) == 2; }
        check("R-1383: the two of a career stand side by side in one row, on the TV and in the phone's four, and a sentence speaks of him and of her", couple);
        System.exit(failed == 0 ? 0 : 1);
    }
}
