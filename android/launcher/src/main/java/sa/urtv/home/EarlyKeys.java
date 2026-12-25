package sa.urtv.home;

/**
 * R-769 (the TV test of build 739: our home ended, three times left: the matches button had the focus): until the favourites are there, only the buttons at
 * the top can take the focus, and Android gives it to one of them. The arrows and OK pressed in that time are kept here, so they neither walk nor open those
 * buttons: the first favourite gets the focus as it comes, and left and right then walk the row from it (steps). OK, up and down are not done later: they
 * would open or leave an app the person has not seen. Any other key goes on, and so does every key once the first one has waited WAIT_MS (a TV whose apps do
 * not come keeps its buttons). Plain Java: tests/EarlyKeysRun.java.
 */
final class EarlyKeys {
    static final long WAIT_MS = 8_000;
    static final int MAX = 12;
    private static final int UP = 19, DOWN = 20, LEFT = 21, RIGHT = 22, OK = 23, ENTER = 66, PAD_ENTER = 160, BUTTON_A = 96;   // KeyEvent's own numbers (FavEdit.owns)

    private final int[] kept = new int[MAX];
    private int n, held;
    private long since = -1;

    /** the keys that choose a place or open one */
    static boolean walks(int key) { return key >= UP && key <= OK || key == ENTER || key == PAD_ENTER || key == BUTTON_A; }

    /** true: the key is ours. {@code waiting}: no app is on the home yet; {@code now}: uptime */
    boolean take(int key, boolean down, int repeat, boolean waiting, long now) {
        if (!down) { boolean ours = key == held; if (ours) held = 0; return ours; }   // the release of a press that was ours
        held = 0;
        if (!waiting || !walks(key)) return false;
        if (since < 0) since = now;
        if (now - since > WAIT_MS) { n = 0; return false; }
        held = key;
        if (repeat == 0 && n < MAX && (key == LEFT || key == RIGHT)) kept[n++] = key == RIGHT ? 1 : -1;
        return true;
    }

    /** the steps kept, in their order, once: 1 to the right, -1 to the left */
    int[] steps() { int[] out = java.util.Arrays.copyOf(kept, n); n = 0; return out; }
}
