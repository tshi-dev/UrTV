package sa.urtv.screensaver;

import java.util.Arrays;
import java.util.Random;

import sa.urtv.screensaver.games.hive.HiveBank;
import sa.urtv.screensaver.games.hive.HiveBoard;
import sa.urtv.screensaver.games.hive.HiveGame;

/** The same reviews, what needed a rule of its own (R-1602 to R-1609): run by tests/games_fair_test.py. */
public class GamesFairClockTest {
    static int failed;
    static void check(String what, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + what); if (!ok) failed++; }

    public static void main(String[] a) {
        AnswerClock c = new AnswerClock(); c.start(10_000);
        check("R-1602: no pause: the plain time, never below 0", c.elapsed(12_400) == 2_400 && c.elapsed(9_000) == 0);
        c.pause(13_000); check("R-1602: while the card is up the time stands still", c.elapsed(12_400) == 2_400 && c.elapsed(15_000) == 3_000);
        c.resume(33_000);
        check("R-1602: an answer from before the pause, read after it, keeps its own time (it was 0.0)", c.elapsed(12_400) == 2_400);
        check("R-1602: an answer after the pause does not count the pause, one during it counts to where it began", c.elapsed(35_000) == 5_000 && c.elapsed(20_000) == 3_000);
        c.pause(40_000); c.pause(41_000); c.resume(50_000); c.resume(51_000); check("R-1602: two pauses, each told twice", c.elapsed(52_000) == 12_000 && c.elapsed(35_000) == 5_000 && c.elapsed(12_400) == 2_400);
        c.start(60_000); check("R-1602: the next question begins at nothing", c.elapsed(61_500) == 1_500);
        // R-1604: the hive: the time is up and a press is on its way
        long[] now = {1_000_000}; HiveBank bank = new HiveBank(); HiveGame.Settings s = new HiveGame.Settings(); s.seconds = 15; s.steal = true;
        HiveGame g = new HiveGame(bank, s, HiveBoard.TEAM_SIDES, () -> now[0], new Random(3)); g.pick(0);
        now[0] += 15_000; boolean waits = g.grace() && g.leftMs() == 0; now[0] += 400; waits &= g.grace(); boolean said = g.press() && g.phase() == HiveGame.Phase.ASK && !g.timeUp(); 
        check("R-1604: the hive: 400 ms after the end the press that was on its way still answers, and has its whole time", waits && said && !g.grace() && g.leftMs() == HiveGame.SAY_MS);
        check("R-1605: the hive: the one who was answering is gone: the question is open again with at least five seconds", g.again() && g.leftMs() == HiveGame.REST_MS && g.phase() == HiveGame.Phase.ASK && !g.timeUp());
        now[0] += HiveGame.REST_MS + HiveGame.GRACE_MS; boolean late = g.grace(); g.tick(); check("R-1604: the hive: nothing waits longer than half a second", !late && g.phase() == HiveGame.Phase.STEAL);
        // R-1606: «خمس خانات»: who sent all the boxes first keeps the bonus, whatever ends the writing
        KhanatEngine k = new KhanatEngine(2, 3, new String[] {"a", "b"}, Arrays.asList("ا", "ب", "ت", "ث", "ج"), new Random(1));
        k.write(); k.stopWith(1); boolean kept = k.phase == KhanatEngine.Phase.REVEAL && k.finisher == 1; for (int b = 0; b < 2; b++) { k.set(0, KhanatEngine.VALID); k.set(1, KhanatEngine.VALID); k.nextBox(); }
        check("R-1606: the first one's five points stay when the clock ends the writing", kept && k.bonusGiven && k.score.points[1] == 25 && k.score.points[0] == 20);
        k.next(); k.write(); k.stopWith(-1); check("R-1606: nobody sent: no finisher", k.phase == KhanatEngine.Phase.REVEAL && k.finisher == -1);
        // R-1609: «وصّف» is explained as it is played
        String[] d = HowToScript.lines(HowToScript.DESCRIBE, HowToScript.PHONES), r = HowToScript.lines(HowToScript.DESCRIBE, HowToScript.REMOTE), m = HowToScript.lines("charades", HowToScript.PHONES);
        String shown = HowToShow.json(HowToShow.of(HowToScript.DESCRIBE, false, x -> x)), mimed = HowToShow.json(HowToShow.of("charades", false, x -> x));
        check("R-1609: its line and the phone's small pictures say describe, never «بدون كلام»; the miming way stays as it was", d[1].equals("وصّفها بدون ما تقولها") && r[1].equals(d[1]) && d[0].equals(m[0]) && d[1].length() <= 42 && shown.contains(d[1]) && !shown.contains("بدون كلام") && mimed.contains("مثّلها بدون كلام") && HowToShow.has(HowToScript.DESCRIBE));
        System.exit(failed == 0 ? 0 : 1);
    }
}
