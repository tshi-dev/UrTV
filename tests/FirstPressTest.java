package sa.urtv.screensaver;

/** For tests/first_press_test.py: who answers a question that is open to everyone (FirstPress), on a plain JVM. */
public final class FirstPressTest {
    static void check(String what, boolean ok) { System.out.println((ok ? "PASS " : "FAIL ") + what); }
    public static void main(String[] a) {
        check("nobody pressed: nobody", FirstPress.of(new long[] {-1, -1, -1}, 2) == -1 && FirstPress.of(new long[0], 5) == -1);
        check("the earliest press, whatever the place", FirstPress.of(new long[] {30, 20, -1, 25}, 0) == 1 && FirstPress.of(new long[] {30, 20, -1, 25}, 3) == 1);
        int[] won = new int[4]; for (int q = 0; q < 8; q++) won[FirstPress.of(new long[] {7, 7, 7, 7}, q)]++;
        check("the same millisecond: the places take turns from question to question, not always the lower one", won[0] == 2 && won[1] == 2 && won[2] == 2 && won[3] == 2 && FirstPress.of(new long[] {7, 9, 7, 7}, 1) == 2);
        FirstPress f = new FirstPress();
        check("a press before a question is open counts for nothing", !f.press(0) && f.who() == -1);
        f.open(3);
        check("the first press keeps the question: a later one, and the same one again, change nothing", f.press(1) && !f.press(0) && !f.press(1) && f.who() == 1);
        f.wrong();
        check("wrong: that person is out for this question and cannot press again, the others may", f.who() == -1 && f.out(1) && !f.press(1) && !f.out(0) && f.press(2) && f.who() == 2);
        f.wrong(); f.wrong();
        check("a call with nobody answering puts nobody out", !f.out(0) && f.press(0));
        f.open(3);
        check("the next question is open to everyone", f.who() == -1 && !f.out(1) && f.press(1));
        check("no such place", !new FirstPress().press(-1) && !f.out(9));
    }
}
