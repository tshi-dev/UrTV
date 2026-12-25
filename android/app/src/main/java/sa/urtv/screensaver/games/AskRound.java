package sa.urtv.screensaver.games;

/**
 * A round of questions that every phone answers at once (no Android): «سباق الحساب», «ألغاز المنطق», «اقرأ الإيموجي», «كمّل الآية», «أقرب رقم». The screens are AskActivity's, the rules each game's own.
 * Someone alone gets one point for each right answer; two or more race for 3, 2 and 1.
 */
public interface AskRound {
    int players();
    int total();
    /** the question's place, from 0 */
    int index();
    boolean over();
    /** an answer of player `p`, once a question: `act` the option (a pick) or `text` what was typed; false when it is not an answer */
    boolean give(int p, int act, String text, long atMs);
    boolean gave(int p);
    void reveal();
    void next();
    void finish();
    int score(int p);
    int gained(int p);
    /** after the answer: is side `side` right, when the phones play together (`team`: the side of each)? By default when one of them is. */
    default boolean right(int[] team, int side) { for (int p = 0; p < team.length; p++) if (team[p] == side && gained(p) > 0) return true; return false; }
}
