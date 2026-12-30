package sa.urtv.home;

/**
 * R-1827: a question that came by itself. A key pressed before it stood on the screen for a short moment was meant for what was there before it, so it is no answer (its repeats
 * and its release neither: they carry the time of their press). Plain Java: tests/HomeCardsRun.java.
 */
public final class FreshAsk {
    private FreshAsk() { }

    static final long MS = 500;

    /** the keys that press what has the focus (KeyEvent's numbers) */
    public static boolean ok(int keyCode) { return keyCode == 23 || keyCode == 66 || keyCode == 160 || keyCode == 96; }

    /** {@code pressed}: when the key went down (0: not known); {@code since}: when the question was drawn (0: not yet) */
    public static boolean early(long pressed, long now, long since) { return since <= 0 || (pressed > 0 ? pressed : now) - since < MS; }
}
