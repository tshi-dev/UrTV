package sa.urtv.screensaver;

/**
 * Who answers a question that is open to everyone (the owner, 28 Dec 2026: the first to press stands large with their name, and nobody can cheat). The TV alone decides, once: the first press
 * keeps the question until the answer is called; called wrong, that person is out for this question and the others may press again. No Android: tests/FirstPressTest.java.
 */
final class FirstPress {
    private int who = -1; private boolean[] out = new boolean[0];

    /**
     * The earliest of `at` (the TV's clock; below 0: did not press), or -1. On the same millisecond the place that comes first round the table, counted from place `start`, which moves on one
     * place with every question: so the same chair does not win every tie.
     */
    static int of(long[] at, int start) {
        int best = -1, n = at.length;
        for (int k = 0; k < n; k++) { int i = (k + start) % n; if (at[i] >= 0 && (best < 0 || at[i] < at[best])) best = i; }
        return best;
    }

    /** a new question for `n` people: everyone may press */
    void open(int n) { who = -1; out = new boolean[n]; }
    /** who answers now, -1: nobody has pressed */
    int who() { return who; }
    /** the first press of someone who may; after it no other press counts */
    boolean press(int p) { if (who >= 0 || p < 0 || p >= out.length || out[p]) return false; who = p; return true; }
    /** the answer was wrong: that person is out for this question, the others may press again */
    void wrong() { if (who >= 0) out[who] = true; who = -1; }
    /** answered this question already, and wrong */
    boolean out(int p) { return p >= 0 && p < out.length && out[p]; }
}
