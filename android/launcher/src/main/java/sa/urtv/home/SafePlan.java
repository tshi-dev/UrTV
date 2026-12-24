package sa.urtv.home;

/**
 * 4.4 the page after a failed home, as approved in pictures (24 Dec 2026): its measures and where the D-pad goes on it. The numbers are px of the 1920 x 1080 screen (scaled by its height);
 * the date, the row of apps and its icons are where «كنبة» has them (CouchPlan), so nothing jumps when the home comes back. No Android in here: tests/SafeLookRun.java.
 */
final class SafePlan {
    private SafePlan() { }

    /** the clock's digits (their text size, their foot, how high ٨ is) and the least they may be when a long message needs the room */
    static final int DIGITS = 300, DIGITS_TOP = 157, DIGITS_H = 221, DIGITS_LEAST = 110, UNDER = 28;
    /** the sheet: a twentieth of the screen free on every side, its corners, what is round its words */
    static final float EDGE = 0.05f;
    static final int RADIUS = 40, PAD_X = 54, PAD_TOP = 42, PAD_FOOT = 42, TITLE = 54, TITLE_APPS = 48, LINE = 34, LINE_GAP = 10, TAIL = 12, PART_GAP = 34;
    /** the gold line, the ring of the seconds, the buttons */
    static final int FILL_H = 8, RING = 104, RING_STROKE = 7, RING_TEXT = 40, BUTTON_H = 104, BUTTON_H_APPS = 84, BUTTON_TEXT = 36, BUTTON_TEXT_APPS = 32, BUTTON_RADIUS = 26, BUTTON_GAP = 22, BUTTON_PAD = 34, BUTTON_ONE = 470;
    /** the row of apps: a cell is its icon and half the gap on either side; the sheet ends over it */
    static final int CELL = CouchPlan.ICON + CouchPlan.ICON_GAP, SHEET_OVER = 250;

    /** the row's own width for n apps, never wider than {@code most} (then it scrolls) */
    static int tray(int n, int most) { return Math.min(most, n * CELL + 2 * CouchPlan.TRAY_X - CouchPlan.ICON_GAP); }

    /** how much of the gold line is full after so long: quick at first, then slower, and never whole: it cannot say that the work is done */
    static float filled(long ms) { return ms <= 0 ? 0f : 0.9f * (1f - (float) Math.exp(-ms / 12_000d)); }

    /** how much of the ring is left */
    static float ring(int left, int from) { return from <= 0 ? 0f : Math.max(0f, Math.min(1f, left / (float) from)); }

    /** the digits' size on the room that the sheet leaves ({@code sheetTop} in px of 1080), 1 as drawn */
    static float digits(float sheetTop) { return Math.max(DIGITS_LEAST / (float) DIGITS_H, Math.min(1f, (sheetTop - UNDER - DIGITS_TOP) / DIGITS_H)); }

    /** the widths of the buttons in one row {@code room} wide: all the same where every word fits so, else each its own with the rest shared; one alone is as wide as it is; null when the words are too long for the row */
    static int[] row(int[] words, int room, int gap) {
        int n = words.length, all = 0, widest = 0, free = room - gap * (n - 1);
        for (int w : words) { all += w; widest = Math.max(widest, w); }
        if (all > free) return null;
        if (n == 1) return words.clone();
        int[] out = new int[n];
        for (int i = 0; i < n; i++) out[i] = widest <= free / n ? free / n : words[i] + (free - all) / n;
        return out;
    }

    static final int FORWARD = 0, BACK = 1, UP = 2, DOWN = 3;

    /**
     * Where a press of the D-pad goes: the stops are the sheet's buttons (0 … buttons - 1), then the apps. Along a row to its end and no further (never round, never into the other row);
     * up from the apps to the button that had the focus last, down to the app that had it. -1: nothing had it, the page's first.
     */
    static int go(int at, int way, int buttons, int apps, int lastButton, int lastApp) {
        if (buttons + apps == 0) return -1;
        if (at < 0 || at >= buttons + apps) return first(buttons, apps);
        boolean app = at >= buttons;
        switch (way) {
            case FORWARD: return at + 1 < (app ? buttons + apps : buttons) ? at + 1 : at;
            case BACK: return at - 1 >= (app ? buttons : 0) ? at - 1 : at;
            case UP: return app && buttons > 0 ? Math.max(0, Math.min(buttons - 1, lastButton)) : at;
            default: return !app && apps > 0 ? buttons + Math.max(0, Math.min(apps - 1, lastApp)) : at;
        }
    }

    /** the page's first focus: the first app, or the first button where there are none */
    static int first(int buttons, int apps) { return apps > 0 ? buttons : buttons > 0 ? 0 : -1; }
}
