import java.util.Arrays;
import java.util.Random;
import sa.urtv.screensaver.games.penalty.PenaltyGame;

/** For tests/penalty_test.py: the rules of «ركلات الترجيح» on a plain JVM. Prints PASS/FAIL lines. */
public class PenaltyTest {
    static int failed;
    static void check(String what, boolean ok, Object extra) { System.out.println((ok ? "PASS " : "FAIL ") + what + (ok ? "" : "  -> " + extra)); if (!ok) failed++; }
    static void kick(PenaltyGame g, boolean goal) { g.choose(g.shooter(), 0); g.choose(g.keeper(), goal ? 2 : 0); g.kick(); g.next(); }
    static PenaltyGame play(String kicks) { PenaltyGame g = new PenaltyGame(); for (char c : kicks.toCharArray()) kick(g, c == '1'); return g; }

    public static void main(String[] a) {
        boolean all = true;
        for (int b = 0; b < 3; b++) for (int k = 0; k < 3; k++) { PenaltyGame g = new PenaltyGame(); g.choose(0, b); g.choose(1, k); g.kick(); all &= g.goal() == (b != k) && g.ballPart() == b && g.keeperPart() == k && g.score(0) == (b != k ? 1 : 0) && g.score(1) == 0; }
        check("the same part is saved, another part is a goal, for all nine ways; only the side that kicks scores", all, "");

        PenaltyGame g = new PenaltyGame(); StringBuilder who = new StringBuilder(); for (int i = 0; i < 9; i++) { who.append(g.shooter()).append(g.keeper()).append(' '); kick(g, i % 2 == 0); }
        check("the ball and the gloves change hands after every kick", who.toString().equals("01 10 01 10 01 10 01 10 01 "), who);

        g = new PenaltyGame(); boolean one = g.choose(0, 1), twice = g.choose(0, 2), bad = g.choose(1, 3) || g.choose(1, -1) || g.choose(2, 0), early = g.kick();
        check("a choice is taken once, a wrong one never, and nothing is kicked before both have chosen", one && !twice && !bad && !early && g.chosen(0) && !g.chosen(1) && !g.ready(), g);
        check("before the kick nothing says what was chosen: not the parts, not the text of the game", g.ballPart() == -1 && g.keeperPart() == -1 && !g.goal() && g.toString().equals("penalty CHOOSE 0:0 after 0"), g);
        g.choose(1, 0); check("ready: also then nothing can be read before kick()", g.ready() && g.ballPart() == -1 && g.keeperPart() == -1, g);
        g.kick(); check("after kick() the first choice stands (1, not the second try 2)", g.ballPart() == 1 && g.keeperPart() == 0 && g.goal() && g.shooter() == 0, g);
        g.next(); check("the next kick begins with nothing chosen", g.ballPart() == -1 && !g.chosen(0) && !g.chosen(1) && g.shooter() == 1, g);
        g.choose(0, 2); g.again(); check("again(): the choices are dropped and the score stays", !g.chosen(0) && g.score(0) == 1 && g.phase() == PenaltyGame.Phase.CHOOSE, g);
        boolean gives = false; for (java.lang.reflect.Method m : PenaltyGame.class.getMethods()) gives |= m.getName().toLowerCase().contains("secret") || m.getReturnType() == int[].class && !m.getName().equals("marks");
        for (java.lang.reflect.Field f : PenaltyGame.class.getDeclaredFields()) if (f.getName().equals("secret") || f.getName().equals("ball")) gives |= !java.lang.reflect.Modifier.isPrivate(f.getModifiers());
        check("the choices are private: no method gives them out", !gives, "");
        g = play("101"); String was = Arrays.toString(g.marks(0)) + Arrays.toString(g.marks(1)) + Arrays.toString(g.marks(0, 10)) + Arrays.toString(g.marks(1, 10)); g.choose(0, 2); g.choose(1, 0);
        check("the marks of the kicks say nothing of a choice, also when both have chosen", g.ready() && was.equals(Arrays.toString(g.marks(0)) + Arrays.toString(g.marks(1)) + Arrays.toString(g.marks(0, 10)) + Arrays.toString(g.marks(1, 10))), was);

        g = play("1111111110"); check("five each, 5 to 4: the end", g.phase() == PenaltyGame.Phase.END && g.winner() == 0 && g.score(0) == 5 && g.score(1) == 4 && g.kicked(1) == 5, g);
        g = play("101010"); check("everybody has all five kicks, also when it is decided before", g.phase() == PenaltyGame.Phase.CHOOSE && g.winner() == -1, g);
        g = play("0101010101"); check("the second side can win", g.winner() == 1, g);
        g = play("1111111111"); check("equal after five: it goes on, one more each", g.phase() == PenaltyGame.Phase.CHOOSE && g.extra() && g.winner() == -1 && g.shooter() == 0, g);
        kick(g, true); check("one scored: the other still kicks", g.phase() == PenaltyGame.Phase.CHOOSE, g);
        PenaltyGame h = play("11111111111"); kick(h, false); check("one scored and the other did not: the end", h.phase() == PenaltyGame.Phase.END && h.winner() == 0 && h.score(0) == 6 && h.score(1) == 5, h);
        kick(g, true); check("both scored: again", g.phase() == PenaltyGame.Phase.CHOOSE, g); kick(g, false); kick(g, false); check("both were saved: again", g.phase() == PenaltyGame.Phase.CHOOSE, g);
        kick(g, false); kick(g, true); check("the first missed and the second scored: the second wins", g.winner() == 1, g);

        g = play("10110111001110"); int all5 = 0; for (int v : g.marks(0, 10)) all5 += v; int five = g.marks(0).length; check("the last page has every kick of a longer game: as many goals marked as the score says", g.phase() == PenaltyGame.Phase.END && g.marks(0, 10).length == 7 && all5 == g.score(0) && five == 5 && g.marks(1, 6).length == 6 && play("1111111110").marks(0, 10).length == 5, g + " " + Arrays.toString(g.marks(0, 10)));

        Random r = new Random(4); boolean fair = true; int longest = 0;
        for (int i = 0; i < 3000; i++) { PenaltyGame q = new PenaltyGame(); int n = 0; while (q.phase() != PenaltyGame.Phase.END && n < 500) { q.choose(1, r.nextInt(3)); q.choose(0, r.nextInt(3)); q.kick(); q.next(); n++; } longest = Math.max(longest, n); fair &= q.phase() == PenaltyGame.Phase.END && q.kicked(0) == q.kicked(1) && q.kicked(0) >= 5 && q.winner() >= 0 && (q.kicked(0) == 5 || Math.abs(q.score(0) - q.score(1)) == 1); }
        check("3,000 whole games: each ends, both sides kicked as often, after more than five the difference is one", fair, longest);

        g = play("101"); check("the marks: goal, saved, to come", Arrays.equals(g.marks(0), new int[] {1, 1, -1, -1, -1}) && Arrays.equals(g.marks(1), new int[] {0, -1, -1, -1, -1}), Arrays.toString(g.marks(0)));
        g = play("1010101010"); g = play("11111111110"); check("the marks after five each: the last five places, the kick to come among them", Arrays.equals(g.marks(0), new int[] {1, 1, 1, 1, 1}) == false && g.marks(0)[4] == 0 && g.marks(1)[4] == -1, Arrays.toString(g.marks(0)) + Arrays.toString(g.marks(1)));

        g = play("111"); g.finish(); check("the people stop early: the result stands", g.phase() == PenaltyGame.Phase.END && g.winner() == 0 && g.score(0) == 2 && g.score(1) == 1, g);
        g = play("11"); g.finish(); check("… and it can be a tie", g.winner() == -1 && g.phase() == PenaltyGame.Phase.END, g);

        boolean turns = true; StringBuilder say = new StringBuilder();
        for (int n = 1; n <= 6; n++) for (int side = 0; side < 2; side++) {   // in a side of n: over 4n kicks everybody has kicked and kept as often
            int[] shot = new int[n], kept = new int[n]; int before = -1;
            for (int k = 0; k < 4 * n; k++) { int p = PenaltyGame.person(k, n); if (n > 2) turns &= p != before; before = p; if (k % 2 == side) shot[p]++; else kept[p]++; }
            for (int p = 0; p < n; p++) turns &= n == 1 || shot[p] == 2 && kept[p] == 2; say.append(n).append(Arrays.toString(shot)).append(Arrays.toString(kept)).append(' ');
        }
        check("a side of 1 to 6 people: every kick the next person, and over the rounds everybody kicks and keeps as often", turns, say);
        int[] c = new int[2]; for (int i = 0; i < 11; i++) c[PenaltyGame.side(i)]++; check("eleven phones: two sides of 6 and 5", c[0] == 6 && c[1] == 5 && PenaltyGame.side(0) == 0 && PenaltyGame.side(1) == 1, Arrays.toString(c));
        System.out.println("DONE"); System.exit(failed > 0 ? 1 : 0);
    }
}
