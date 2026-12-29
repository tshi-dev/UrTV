package sa.urtv.home;

/**
 * The sizes and the place of a small menu (MenuBox: the app's and the card's, R-1560). The box is as wide as its longest line needs with its pads, never
 * less and never a fixed width; at most the screen less its margins, and always on the screen: over what it belongs to, else under it, else beside it, and
 * when it is taller than the screen it is as tall as the screen and its rows scroll. Pixels in, pixels out; no Android in here (tests/options_fit_test.py runs it).
 */
final class OptionsFit {
    private OptionsFit() { }

    /** dp at the usual letters: a row is ROOM round a line of LINE, and only the line grows with the letters (38 dp in all) */
    static final int ROOM = 16, LINE = 22;

    /** the box's width: what its longest line needs with the pads ({@code widestRow}), never past the screen less a margin each side */
    static int width(int widestRow, int screenW, int margin) {
        return Math.max(1, Math.min(widestRow, Math.max(1, screenW - 2 * margin)));
    }

    /** the box's left edge: centred on the app, moved in when it would leave the screen */
    static int left(int centreX, int w, int screenW, int margin) {
        int x = centreX - w / 2;
        return Math.max(margin, Math.min(x, screenW - margin - w));
    }

    /** a row's height in dp for letters {@code k} times the usual; a font whose own line is taller gets that and a little room */
    static int rowHeight(float k, float density, int lineH, int room) {
        return Math.max(Math.round((ROOM + LINE * k) * density), lineH + room);
    }

    /**
     * {x, y, height} of a box {@code w} wide that would be {@code h} high, for a thing at l, t, r, b: over it, under it, or beside it (the side the reading
     * goes to first), in that order, the first that has room; with room nowhere it lies over the thing, whole on the screen.
     */
    static int[] place(int l, int t, int r, int b, int w, int h, int screenW, int screenH, int gap, int margin, boolean rtl) {
        int high = Math.max(1, Math.min(h, screenH - 2 * margin)), x = left((l + r) / 2, w, screenW, margin);
        if (t - gap - high >= margin) return new int[] {x, t - gap - high, high};
        if (b + gap + high <= screenH - margin) return new int[] {x, b + gap, high};
        int before = l - gap - w, after = r + gap;
        boolean one = before >= margin, two = after + w <= screenW - margin;
        if (one || two) x = rtl ? one ? before : after : two ? after : before;
        return new int[] {x, Math.max(margin, Math.min((t + b) / 2 - high / 2, screenH - margin - high)), high};
    }
}
