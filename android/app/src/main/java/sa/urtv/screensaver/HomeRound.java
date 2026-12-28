package sa.urtv.screensaver;

/** One remote per home. The first TV judges by elapsed time, never by comparing the two clocks. */
final class HomeRound {
    static final int COUNT = 5, WAIT = 400, TIME = QuizRoom.QUESTION_MS;
    static final int TIE = 3, NONE = 0, FIRST = 1, SECOND = 2;
    int index, first, second, winner;
    private int correct;
    private final int[] pressed = {-1, -1};
    private long start, settle;
    private boolean open;

    void begin(long now, int right) {
        correct = right;
        start = now;
        settle = now + TIME + WAIT;
        pressed[0] = pressed[1] = -1;
        open = true;
    }

    /** At most the outside room's allowance for travel. One press each, even if wrong. */
    void press(int side, int card, int option, int elapsed, long now) {
        long age = now - start;
        if (!open || card != index || pressed[side] >= 0 || option < 0 || option >= 4 ||
                elapsed < 0 || elapsed >= TIME || age < 0 || now > settle) return;
        int at = (int) Math.max(age - PhoneRoom.AGO_MAX, Math.min(age, elapsed));
        if (at >= TIME) return;
        pressed[side] = option == correct ? at : TIME;
        if (option == correct) settle = Math.min(settle, now + WAIT);
    }

    boolean judge(long now) {
        if (!open || now < settle && (pressed[0] < 0 || pressed[1] < 0)) return false;
        int a = pressed[0] < 0 ? TIME : pressed[0], b = pressed[1] < 0 ? TIME : pressed[1];
        award(a == b ? a == TIME ? NONE : TIE : a < b ? FIRST : SECOND);
        return true;
    }

    void award(int result) {
        open = false;
        winner = result;
        if ((result & FIRST) != 0) first++;
        if ((result & SECOND) != 0) second++;
    }
}
