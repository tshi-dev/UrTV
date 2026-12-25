package sa.urtv.screensaver;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;

/**
 * «الأسرع» with one remote (no Android, tests/QuizTeamsTest.java; docs/QUIZ.md): each question belongs to ONE side, in turns. Right is a point, wrong is nothing and the right answer is
 * shown; then the next side's own question. Every side gets the same number of questions. A draw for the first place at the end: one more question for each of the tied, up to three times.
 * A round that comes over from the phones goes on here with its points (the second constructor), and says what is left of it when it goes back (left, drawn).
 * The time is only a guide: when it runs out nothing is lost. One side alone (n = 1) is someone playing for their own best result: no draw, no turns.
 */
final class QuizTeams {
    static final int MAX = 6, EXTRA = 3;
    enum Phase { ASK, SHOWN, END }

    final int n, each; final int[] points, asked;
    private final List<QuizRoom.Q> qs; private final LongSupplier clock; private final long timeMs;
    Phase phase = Phase.ASK; int picked = -1; boolean right;
    /** what a right answer is worth: a round of «الأسرع» that began on the phones counts in hundreds */
    int worth = 1;
    private int at, side, extra; private List<Integer> turn = new ArrayList<>(); private int turnAt; private final int plain, before; private long since, pausedAt;

    /** how many questions each side gets when about `count` were asked for: never fewer in all */
    static int each(int count, int sides) { return (count + sides - 1) / sides; }
    /** how many questions to pick: everyone's, and the ones of a draw */
    static int wanted(int count, int sides) { return each(count, sides) * sides + (sides > 1 ? sides * EXTRA : 0); }

    /** `timeMs` 0: no time. Fewer questions than asked for (a small category): every side still gets the same number. */
    QuizTeams(int sides, int count, List<QuizRoom.Q> questions, long timeMs, LongSupplier clock) {
        n = Math.max(1, Math.min(MAX, sides)); each = Math.max(0, Math.min(each(count, n), questions.size() / n)); qs = new ArrayList<>(questions);
        points = new int[n]; asked = new int[n]; this.timeMs = timeMs; this.clock = clock;
        for (int r = 0; r < each; r++) for (int s = 0; s < n; s++) turn.add(s);
        plain = turn.size(); before = 0;
        if (turn.isEmpty()) phase = Phase.END; else open();
    }
    /**
     * The round goes on from the phones: the `points` of the sides, how many questions each had to itself (`asked`), how many are over (`before`) and how many are `left`. Who had fewest is asked first,
     * until all had the same number. `drawn`: the sides that still play for a draw, in its extra round number `extras`; null: questions of the round, for everybody.
     */
    QuizTeams(int[] points, int[] asked, int before, int left, boolean[] drawn, int extras, List<QuizRoom.Q> questions, long timeMs, LongSupplier clock) {
        n = points.length; each = 0; qs = new ArrayList<>(questions); this.points = points.clone(); this.asked = asked.clone(); this.timeMs = timeMs; this.clock = clock; this.before = before;
        if (drawn != null) { extra = extras; for (int s = 0; s < n; s++) if (drawn[s] && turn.size() < qs.size()) turn.add(s); plain = 0; }
        else { int[] k = asked.clone(); while (left > 0 && turn.size() < qs.size() && (turn.size() < left || !same(k))) { int s = 0; for (int i = 1; i < n; i++) if (k[i] < k[s]) s = i; k[s]++; turn.add(s); } plain = turn.size(); }
        if (turn.isEmpty()) phase = Phase.END; else open();
    }
    private static boolean same(int[] v) { for (int x : v) if (x != v[0]) return false; return true; }
    private void open() { side = turn.get(turnAt); asked[side]++; phase = Phase.ASK; picked = -1; right = false; since = clock.getAsLong(); }

    QuizRoom.Q current() { return qs.get(at); }
    int side() { return side; }
    /** the question's number for everyone, from 1, and how many there are before a draw */
    int number() { return Math.min(before + turnAt + 1, total()); }
    int total() { return before + plain; }
    /** how many of the questions were opened */
    int seen() { return turn.isEmpty() ? 0 : at + 1; }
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
        picked = i; right = i == current().correct; if (right) points[side] += worth; phase = Phase.SHOWN; return true;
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
    /** how many questions are over when the round goes to the phones, and how many it still asks there (`planned`: how many the whole round has); the open one is asked again */
    int over() { return before + seen() - (phase == Phase.ASK ? 1 : 0); }
    int forPhones(int planned) { return drawn() != null ? EXTRA - extras() + 1 : left() == 0 ? 0 : Math.max(1, Math.min(left(), planned - over())); }
    /** the same for a round that comes from the phones: how many questions must be ready, with the ones of a draw */
    static int ready(int left, int sides) { return sides > 1 ? left + sides + sides * EXTRA : left; }
    /** what is left when the round goes on on the phones: the questions of the round still to come, the open one among them */
    int left() { return phase == Phase.END ? 0 : Math.max(0, plain - turnAt - (phase == Phase.SHOWN ? 1 : 0)); }
    /** the sides that still play for a draw, when that is what comes now; null: a question of the round, or nothing any more */
    boolean[] drawn() {
        int from = phase == Phase.SHOWN ? turnAt + 1 : turnAt; if (phase == Phase.END || (from < turn.size() && extra == 0)) return null;
        List<Integer> v = from < turn.size() ? turn.subList(from, turn.size()) : tied(); if (v.isEmpty()) return null;
        boolean[] d = new boolean[n]; for (int s : v) d[s] = true; return d;
    }
    /** the number of the extra round that `drawn` is about */
    int extras() { return phase == Phase.SHOWN && turnAt + 1 >= turn.size() ? extra + 1 : extra; }
    /** the sides that share the first place, null when one is ahead */
    static boolean[] level(int[] points) {
        int best = points[0], k = 0; for (int p : points) best = Math.max(best, p); boolean[] d = new boolean[points.length];
        for (int s = 0; s < d.length; s++) if (points[s] == best) { d[s] = true; k++; } return k < 2 ? null : d;
    }
    /** «إنهاء الجولة» */
    void finish() { phase = Phase.END; }
}
