package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** «الأسرع» with one remote (QuizTeams), on a plain JVM with a fake clock; run by tests/quiz_test.py */
public final class QuizTeamsTest {
    static int failed; static long[] now = {1000};
    static void check(String what, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + "teams: " + what); if (!ok) failed++; }
    static List<QuizRoom.Q> qs(int n) { List<QuizRoom.Q> v = new ArrayList<>(); for (int i = 0; i < n; i++) v.add(new QuizRoom.Q("q" + i, new String[] {"a", "b", "c", "d"}, i % 4)); return v; }
    static QuizTeams game(int sides, int count, long ms) { return new QuizTeams(sides, count, qs(QuizTeams.wanted(count, sides)), ms, () -> now[0]); }
    static void right(QuizTeams g) { g.answer(g.current().correct); }
    static void wrong(QuizTeams g) { g.answer((g.current().correct + 1) % 4); }

    public static void main(String[] a) {
        for (int sides = 1; sides <= 6; sides++) for (int count : new int[] {5, 10, 15}) {
            QuizTeams g = game(sides, count, 0); boolean turns = true; int k = 0; java.util.Set<String> seen = new java.util.HashSet<>(); boolean fresh = true;
            while (g.phase != QuizTeams.Phase.END) { turns &= g.extra() || g.side() == k % sides; fresh &= seen.add(g.current().text); if (g.side() == 0) right(g); else wrong(g); g.next(); k++; }
            int[] want = new int[sides]; Arrays.fill(want, QuizTeams.each(count, sides));
            if (!turns || !fresh || !Arrays.equals(want, g.asked) || g.points[0] != want[0] || k < count) check(sides + " sides, " + count + " questions: " + Arrays.toString(g.asked), false);
        }
        check("1 to 6 sides, 5 to 15 questions: in turns, the same number each, none twice, never fewer than asked for", true);
        QuizTeams g = game(2, 5, 0);
        check("5 questions for 2 teams are 3 each", g.each == 3 && g.total() == 6 && g.number() == 1);
        right(g); check("right: one point, the answer is shown, whose turn is next", g.right && g.points[0] == 1 && g.phase == QuizTeams.Phase.SHOWN && g.nextSide() == 1);
        check("an answer counts once", !g.answer(0) && g.points[0] == 1);
        g.next(); wrong(g); check("wrong: no point, the other team's is untouched", !g.right && g.points[1] == 0 && g.points[0] == 1);
        g.next(); wrong(g); g.next(); right(g); g.next(); right(g); g.next(); right(g);
        check("a draw: 2 and 2 after the last question, the first of the tied is next", g.points[0] == 2 && g.points[1] == 2 && g.nextSide() == 0);
        g.next(); check("one more question for each of the tied", g.extra() && g.phase == QuizTeams.Phase.ASK && g.side() == 0); right(g); g.next(); check("the other one gets its own too", g.side() == 1 && g.phase == QuizTeams.Phase.ASK); wrong(g); check("no more after it", g.nextSide() == -1); g.next();
        check("the draw is settled: the end", g.phase == QuizTeams.Phase.END && g.points[0] == 3 && g.asked[0] == g.asked[1]);
        g = game(3, 5, 0); while (!g.extra() && g.phase != QuizTeams.Phase.END) { if (g.side() == 1) wrong(g); else right(g); g.next(); }
        check("three teams, two of them tied: only the two play on", g.extra() && g.side() == 0 && g.nextSide() == 2);
        g = game(4, 5, 0); int k = 0; while (g.phase != QuizTeams.Phase.END && k++ < 100) { right(g); g.next(); }
        check("a draw that never breaks ends after three more questions each", g.phase == QuizTeams.Phase.END && g.asked[0] == 2 + QuizTeams.EXTRA && g.asked[3] == g.asked[0]);
        g = new QuizTeams(2, 5, qs(7), 0, () -> now[0]); check("a small category: the same number for each", g.each == 3); while (g.phase != QuizTeams.Phase.END) { right(g); g.next(); } check("and no draw question that only one could get", g.asked[0] == 3 && g.asked[1] == 3);
        g = game(1, 5, 0); while (g.phase != QuizTeams.Phase.END) { right(g); g.next(); } check("alone: five questions, five points, no draw", g.points[0] == 5 && g.asked[0] == 5);
        g = game(2, 5, 20000); now[0] += 21000; check("the time is a guide: at zero the question still waits", g.leftMs() == 0 && g.phase == QuizTeams.Phase.ASK); right(g); check("and a late right answer is a point", g.points[0] == 1);
        g.next(); now[0] += 5000; g.pause(); now[0] += 60000; check("the pause stops the time", g.leftMs() == 15000); g.resume(); now[0] += 1000; check("and it goes on where it stopped", g.leftMs() == 14000);
        g.finish(); check("the round can be ended at any moment", g.phase == QuizTeams.Phase.END);
        g = new QuizTeams(4, 5, qs(2), 0, () -> now[0]); check("no questions for everyone: it never opens", g.phase == QuizTeams.Phase.END);
        if (failed > 0) System.exit(1);
    }
}
