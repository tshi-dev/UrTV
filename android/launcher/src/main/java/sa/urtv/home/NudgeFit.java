package sa.urtv.home;

/**
 * R-978: how the notice strip stands on the top row when the open row of buttons and the weather leave it little room (large letters, English, «tvOS»). It used to be pushed off the
 * weather and back over the buttons. It takes the first way that fits between the two; once narrower it stays so while the same notice is up, so it does not jump
 * as the row opens and closes under the remote. No Android in here: tests/NudgeFitRun.java.
 */
final class NudgeFit {
    private NudgeFit() { }

    /** the words as they are, the words in two short lines, the buttons alone, a line of its own under the row */
    static final int WHOLE = 0, SHORT = 1, BUTTONS = 2, UNDER = 3;
    /** two lines of the words need a little more than half of the one line */
    static final float HALF = 0.62f;

    /**
     * {@code room}: px free between the buttons and the weather, the gaps taken off; {@code whole}: the strip's width with its words as they are; {@code words}: the words alone, in one
     * line; {@code buttons}: the strip without them; {@code said}: the button says it all («اختر المدينة»), so the words may go
     */
    static int pick(int was, float room, float whole, float words, float buttons, boolean said) {
        int how = whole <= room ? WHOLE : buttons + words * HALF <= room ? SHORT : said && buttons <= room ? BUTTONS : UNDER;
        return Math.max(how, was);
    }

    /** the free px between the row of buttons and the words at the other end: {left, right} of each, {@code gap} beside both; without words, to the screen's edge {@code edge} px in */
    static float room(float[] bar, float[] words, float screen, float edge, float gap) {
        boolean left = (bar[0] + bar[1]) / 2 < screen / 2;
        float from = left ? bar[1] + gap : bar[0] - gap, to = words == null ? (left ? screen - edge : edge) : left ? words[0] - gap : words[1] + gap;
        return left ? to - from : from - to;
    }
}
