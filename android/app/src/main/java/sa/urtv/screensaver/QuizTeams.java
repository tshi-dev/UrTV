package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;

/**
 * «الأسرع» with one remote (no Android, tests/QuizTeamsTest.java; docs/QUIZ.md): each question belongs to ONE side, in turns. Right is a point, wrong is nothing and the right answer is
 * shown; then the next side's own question. Every side gets the same number of questions. A draw for the first place at the end: one more question for each of the tied, up to three times.
 * The time is only a guide: when it runs out nothing is lost. One side alone (n = 1) is someone playing for their own best result: no draw, no turns.
 */
final class QuizTeams {
    static final int MAX = 6, EXTRA = 3;
    enum Phase { ASK, SHOWN, END }

    final int n, each; final int[] points, asked;
    private final List<QuizRoom.Q> qs; private final LongSupplier clock; private final long timeMs;
    Phase phase = Phase.ASK; int picked = -1; boolean right;
    private int at, side, extra; private List<Integer> turn = new ArrayList<>(); private int turnAt; private long since, pausedAt;

    /** how many questions each side gets when about `count` were asked for: never fewer in all */
    static int each(int count, int sides) { return (count + sides - 1) / sides; }
    /** how many questions to pick: everyone's, and the ones of a draw */
    static int wanted(int count, int sides) { return each(count, sides) * sides + (sides > 1 ? sides * EXTRA : 0); }

    /** `timeMs` 0: no time. Fewer questions than asked for (a small category): every side still gets the same number. */
    QuizTeams(int sides, int count, List<QuizRoom.Q> questions, long timeMs, LongSupplier clock) {
        n = Math.max(1, Math.min(MAX, sides)); each = Math.max(0, Math.min(each(count, n), questions.size() / n)); qs = new ArrayList<>(questions);
        points = new int[n]; asked = new int[n]; this.timeMs = timeMs; this.clock = clock;
        for (int r = 0; r < each; r++) for (int s = 0; s < n; s++) turn.add(s);
        if (turn.isEmpty()) phase = Phase.END; else open();
    }
    private void open() { side = turn.get(turnAt); asked[side]++; phase = Phase.ASK; picked = -1; right = false; since = clock.getAsLong(); }

    QuizRoom.Q current() { return qs.get(at); }
    int side() { return side; }
    /** the question's number for everyone, from 1, and how many there are before a draw */
    int number() { return Math.min(turnAt + 1, total()); }
    int total() { return n * each; }
    /** a question of a draw */
    boolean extra() { return extra > 0; }
    boolean timed() { return timeMs > 0; }
    long timeMs() { return timeMs; }
    long leftMs() { return phase != Phase.ASK ? 0 : Math.max(0, timeMs - ((pausedAt > 0 ? pausedAt : clock.getAsLong()) - since)); }
    void pause() { if (pausedAt == 0) pausedAt = clock.getAsLong(); }
    void resume() { if (pausedAt > 0) { since += clock.getAsLong() - pausedAt; pausedAt = 0; } }

    /** the side's answer, once; true when it was taken */
    boolean answer(int i) {
        if (phase != Phase.ASK || i < 0 || i > 3) return false;
        picked = i; right = i == current().correct; if (right) points[side]++; phase = Phase.SHOWN; return true;
    }
    /** whose question comes after this one: -1 when this was the last */
    int nextSide() { if (turnAt + 1 < turn.size()) return turn.get(turnAt + 1); List<Integer> t = tied(); return t.isEmpty() ? -1 : t.get(0); }
    /** after the answer: the next side's question, the draw's, or the end */
    void next() {
        if (phase != Phase.SHOWN) return;
        if (turnAt + 1 >= turn.size()) { List<Integer> t = tied(); if (t.isEmpty()) { phase = Phase.END; return; } extra++; turn.addAll(t); }
        turnAt++; at++; open();
    }
    /** the sides that share the first place and still have a question each; empty: no draw, or no more of it */
    private List<Integer> tied() {
        List<Integer> t = new ArrayList<>(); if (n == 1 || extra >= EXTRA) return t;
        int best = 0; for (int p : points) best = Math.max(best, p);
        for (int s = 0; s < n; s++) if (points[s] == best) t.add(s);
        if (t.size() < 2 || at + t.size() >= qs.size()) t.clear();
        return t;
    }
    /** «إنهاء الجولة» */
    void finish() { phase = Phase.END; }
}
