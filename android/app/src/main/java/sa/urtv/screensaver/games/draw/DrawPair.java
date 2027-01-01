package sa.urtv.screensaver.games.draw;

/**
 * «ارسم وخمّن» for two people: the rules (no Android, tests/PairGamesTest.java). They play together: one draws, the other guesses, a right guess is a point for both and the next word comes at
 * once; then they change places. A turn ends with its time; without a time after WORDS words. Each draws `turns` times. Three to ten people are DrawGame. docs/GAMES-NEW.md.
 */
public final class DrawPair {
    public static final int PLAYERS = 2, WORDS = 5;
    public enum Phase { DRAW, REVEAL, END }

    public final int turns; public final boolean timed; public Phase phase = Phase.DRAW;
    /** round: which turn; known: the words they got in the whole game; out: the words this turn has had, the one on the paper too */
    public int round, known, out; public String word = "", alt = "";

    public DrawPair(int turns, boolean timed) { if (turns < 1) throw new IllegalArgumentException("turns"); this.turns = turns; this.timed = timed; }
    public int rounds() { return turns * PLAYERS; }
    public int drawer() { return round % PLAYERS; }
    public int guesser() { return 1 - drawer(); }
    public boolean last() { return round + 1 >= rounds(); }

    public void setWord(String ar, String en) { if (phase != Phase.DRAW) return; word = ar == null ? "" : ar; alt = en == null ? "" : en; out++; }
    /** a guess: true when it is the word (one point, once a word); the caller then deals the next one, or ends the turn (`full`) */
    public boolean guess(int p, String text) {
        if (phase != Phase.DRAW || p != guesser() || won || !DrawGame.same(text, word, alt)) return false;
        known++; won = true; return true;
    }
    private boolean won;
    /** the word on the paper is done (they have it, or want another one): true when another one may come, false when the turn is over */
    public boolean another() { won = false; return phase == Phase.DRAW && (timed || out < WORDS); }
    /** no other word comes after this one: the turn has no time and has had its words */
    public boolean lastWord() { return !timed && out >= WORDS; }
    public void endTurn() { if (phase == Phase.DRAW) phase = Phase.REVEAL; }
    public void next() { if (phase != Phase.REVEAL) return; round++; out = 0; won = false; word = ""; alt = ""; phase = round >= rounds() ? Phase.END : Phase.DRAW; }
    public void finish() { phase = Phase.END; }
}
