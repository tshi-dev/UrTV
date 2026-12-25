package sa.urtv.screensaver.games.remote;

/**
 * A choice game on one remote, teams in turns (docs/GAMES-REMOTE.md; no Android, tests/ReciterTest.java): a question belongs to ONE side, the side talks, one person moves over the options and presses OK.
 * The first OK marks, a second on the same option confirms: a child's slip costs nothing, and there is no extra window to read. Right: one point; wrong: nothing, the right one is shown. Every side
 * gets the same number of questions; a draw for the first place at the end gives one more question to each of the tied, once, and what is still equal then is shared.
 * With one side («لحالي») it is a person alone: the same, without turns.
 *
 * The game asks nothing of the content: it says how many options there are and which is right (`ask`), and may hold the answer back while something must be heard to its end (`hold` / `release`: the verse of
 * «من القارئ؟»): what was confirmed meanwhile waits, nothing is shown before. The screen is GameActivity's TeamTurnView.
 */
public final class TeamTurns {
    public static final int MAX_SIDES = 10, POINTS = 1;
    public enum Phase { ASK, ANSWER, END }

    public final int sides, each; public final int[] score;
    public Phase phase = Phase.ASK;
    /** whose question it is; how many were asked before it; the option marked by the first OK, the one confirmed (-1: none, or the time was over) */
    public int turn, asked, marked = -1, chosen = -1;
    private int options, right; private boolean held, locked; private boolean[] extra; private int extraLeft;

    /** `each` questions for every side; `points` and `first` go on from another way of playing (null and 0: from the start) */
    public TeamTurns(int sides, int each, int[] points, int first) {
        if (sides < 1 || sides > MAX_SIDES || each < 1) throw new IllegalArgumentException("sides");
        this.sides = sides; this.each = each; score = new int[sides]; turn = Math.floorMod(first, sides);
        if (points != null) System.arraycopy(points, 0, score, 0, Math.min(sides, points.length));
    }
    /** the question in hand: how many options, and which is right. Asking again (after a pause, or the other way of playing) forgets the mark. */
    public void ask(int options, int right, boolean hold) { this.options = options; this.right = right; held = hold; marked = chosen = -1; locked = false; if (phase != Phase.END) phase = Phase.ASK; }
    public int right() { return right; }
    public boolean held() { return held; }
    /** an answer was confirmed and waits for the end of what is heard */
    public boolean locked() { return locked; }
    /** the extra questions of a draw are on */
    public boolean draw() { return extra != null; }

    /** OK on an option: the first marks it, a second on the same one confirms. True when it was confirmed. */
    public boolean press(int option) {
        if (phase != Phase.ASK || locked || option < 0 || option >= options) return false;
        if (marked != option) { marked = option; return false; }
        chosen = option; locked = true; settle();
        return true;
    }
    /** it is heard once more: the answer waits again */
    public void hold() { if (phase == Phase.ASK) held = true; }
    /** what had to be heard is over: a confirmed answer is shown now */
    public void release() { held = false; settle(); }
    /** the time is over: what was marked is the answer, else none (never while something is still heard) */
    public void timeOver() { if (phase != Phase.ASK || held || locked) return; chosen = marked; locked = true; settle(); }
    private void settle() {
        if (!locked || held || phase != Phase.ASK) return;
        phase = Phase.ANSWER;
        if (chosen == right) score[turn] += POINTS;
    }
    public boolean wasRight() { return phase == Phase.ANSWER && chosen == right; }

    /** how many questions are still to come after this one, the extra ones not counted */
    public int left() { return Math.max(0, sides * each - asked - 1); }
    public int total() { return sides * each; }
    /** the next side's question (the caller then says which with `ask`), or the end */
    public void next() {
        if (phase != Phase.ANSWER) return;
        asked++; phase = Phase.ASK; marked = chosen = -1; locked = false;
        if (extra == null && asked < sides * each) { turn = (turn + 1) % sides; return; }
        if (extra == null) {   // every side had the same number: a draw for the first place?
            int best = 0, n = 0; for (int s : score) best = Math.max(best, s); for (int s : score) if (s == best) n++;
            if (sides < 2 || n < 2 || best == 0) { phase = Phase.END; return; }
            extra = new boolean[sides]; extraLeft = n; for (int i = 0; i < sides; i++) extra[i] = score[i] == best;
        }
        if (extraLeft-- == 0) { phase = Phase.END; return; }
        do turn = (turn + 1) % sides; while (!extra[turn]);
        extra[turn] = false;
    }
    /** who has the next question, -1 when this was the last (the answer screen says it) */
    public int after() {
        if (phase != Phase.ANSWER) return -1;
        TeamTurns t = copy(); t.next();
        return t.phase == Phase.END ? -1 : t.turn;
    }
    /** the round goes on on the phones, where a question is for every side: how many are still to come, the one in hand among them (0: the answer on the screen was the last). A draw's extra questions become one. */
    public int forAll() {
        boolean over = phase == Phase.ANSWER; if (phase == Phase.END || (over && after() < 0)) return 0;
        int left = sides * each - asked - (over ? 1 : 0); return extra != null || left <= 0 ? 1 : PhoneChoice.eachFrom(left, sides);
    }
    /** the sides that still play for a draw, when that question on the phones is the extra one; null: it is a question of the round, for everybody */
    public boolean[] drawn() {
        if (phase == Phase.ASK) { if (extra == null) return null; boolean[] v = extra.clone(); v[turn] = true; return v; }
        if (phase != Phase.ANSWER || after() < 0) return null;
        TeamTurns t = copy(); t.next(); return t.drawn();
    }
    private TeamTurns copy() { TeamTurns t = new TeamTurns(sides, each, score, turn); t.asked = asked; t.extraLeft = extraLeft; t.extra = extra == null ? null : extra.clone(); t.phase = phase; return t; }
    /** ended from the pause card, or nothing is left to ask */
    public void finish() { phase = Phase.END; }
}
