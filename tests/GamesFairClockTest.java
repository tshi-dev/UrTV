package sa.urtv.screensaver;

import java.util.Random;

/** The same reviews, what needed a rule of its own (R-1602 to R-1605): run by tests/games_fair_test.py. */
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
        System.exit(failed == 0 ? 0 : 1);
    }
}
