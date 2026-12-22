package sa.urtv.home;

/**
 * 4.4 the look «كنبة», whole (the owner's «yes» on four pictures, 22 Dec 2026; docs/design/LAYOUT.md §10): one tall light clock behind the scenery, one
 * row of up to three cards and one glass tray of icons, all between the same two edges. The numbers are px of the 1920 x 1080 screen (px() scales them by its
 * height) and are the approved pictures' own. No Android in here: tests/CouchPlanRun.java checks them. The other looks use none of it.
 */
final class CouchPlan {
    private CouchPlan() { }

    /** the look's two edges: the tray of eleven icons is exactly this wide (11 x 112 + 10 x 26 + 2 x 28 = 1548), centred */
    static final int SIDE = 186, WIDTH = 1920 - 2 * SIDE;

    // ---- the tray
    static final int ICON = 112, ICON_GAP = 26, ICON_GAP_MAX = 64, ICON_RADIUS = 28, TRAY_X = 28, TRAY_Y = 22, TRAY_H = ICON + 2 * TRAY_Y, TRAY_RADIUS = 44, TRAY_BOTTOM = 54;
    /** the focused icon: grown about its centre, a little up, a white ring round it; its name under the tray */
    static final float FOCUS = 1.16f;
    static final int LIFT = 8, RING = 4, NAME = 22, NAME_GAP = 5;
    static final long FOCUS_MS = 240;

    // ---- the cards
    static final int CARD_H = 128, CARD_GAP = 28, CARD_RADIUS = 28, CARD_BOTTOM = 242, CARDS = 3;

    // ---- the top
    static final int DATE = 34, DATE_TOP = 60, HELLO = 28, HELLO_TOP = 62, BUTTON = 72, BUTTON_TOP = 50;

    // ---- the clock: a light face, 300 px and 1.3 times as tall; the digit ٨ (or 8) is DIGIT high
    static final int DIGIT = 288, CLOCK_TOP = 137, CLOCK_TOP_MIN = 112;
    static final float TALL = 1.3f, SPACING = -0.02f;
    /** the most of the digits' height the scenery may cover, from their foot (the owner: every minute stays readable) */
    static final float COVER = 0.2f;

    static int px(float v, int screenH) { return Math.round(v * screenH / 1080f); }

    /**
     * The tray for {@code icons} tiles over {@code cards} cards: {left, width, gap} on a 1920 wide screen. With two or three cards it is as wide as their
     * row (the same two edges; fewer icons stand a little further apart, in its middle); with one card or none it hugs its icons. Never wider than the
     * row: more icons scroll in it.
     */
    static int[] tray(int icons, int cards) {
        int n = Math.max(1, icons), own = n * ICON + (n - 1) * ICON_GAP + 2 * TRAY_X;
        int w = cards >= 2 ? WIDTH : Math.min(WIDTH, own), gap = ICON_GAP;
        if (n > 1 && own < w) gap = Math.min(ICON_GAP_MAX, (w - 2 * TRAY_X - n * ICON) / (n - 1));
        return new int[] {(1920 - w) / 2, w, gap};
    }

    /** the row for {@code n} cards: {left, width}. Two or three fill it edge to edge; one is a card of the three, in the middle, never a slab across the screen */
    static int[] row(int n) {
        int w = n >= 2 ? WIDTH : card(3);
        return new int[] {(1920 - w) / 2, w};
    }

    /** a card's width among {@code n} */
    static int card(int n) { return n <= 1 ? card(3) : (WIDTH - (n - 1) * CARD_GAP) / n; }

    /** card {@code i} of {@code n}, from the start side: its left on the screen ({@code rtl}: the first is at the right) */
    static int cardLeft(int i, int n, boolean rtl) {
        int[] r = row(n);
        int at = rtl ? n - 1 - i : i;
        return at == n - 1 ? r[0] + r[1] - card(n) : r[0] + at * (card(n) + CARD_GAP);   // the last ends on the edge itself, whatever the division left over
    }

    /** the cards the page shows: at most three with the notice's card, which takes the last place */
    static int pageCards(int chosen, boolean notice) { return Math.max(0, Math.min(chosen, notice ? CARDS - 1 : CARDS)); }

    /**
     * Where the digits' top goes (px of 1080) over a scenery whose top is {@code sky} (any number of columns over the screen's width; 1080: none there):
     * CLOCK_TOP, or as much higher as it takes for the scenery to cover no more than COVER of them between {@code left} and {@code right}; -1 when even
     * CLOCK_TOP_MIN does not do it: then the clock stands in front of the scenery, at CLOCK_TOP.
     */
    static int clockTop(int[] sky, int left, int right) {
        int peak = peak(sky, left, right), top = Math.min(CLOCK_TOP, peak - DIGIT + (int) (COVER * DIGIT));
        return top >= CLOCK_TOP_MIN ? top : -1;
    }

    /** the scenery's highest point between two x (px of 1920), 1080 when there is none */
    static int peak(int[] sky, int left, int right) {
        int p = 1080;
        if (sky == null || sky.length == 0) return p;
        int a = Math.max(0, left * sky.length / 1920), b = Math.min(sky.length - 1, right * sky.length / 1920);
        for (int c = a; c <= b; c++) p = Math.min(p, sky[c]);
        return p;
    }

    /** the digits' box {left, top, right, bottom} on a w x h screen (what the other blocks keep clear of) */
    static int[] clockBox(int w, int h) {
        int half = px(380, h), top = px(CLOCK_TOP - 24, h);
        return new int[] {w / 2 - half, top, w / 2 + half, px(CLOCK_TOP + DIGIT + 12, h)};
    }

    // ---- the colours: a scene's own dark, in the shades over the photo and in the glass

    /** the scene's dark: its mean colour's hue brought down to a deep shade (the approved three: 18,14,28 night, 30,24,12 golden, 20,16,30 Riyadh) */
    static int tint(int[] px) {
        if (px == null || px.length == 0) return 0x14121C;
        long r = 0, g = 0, b = 0;
        for (int p : px) { r += (p >> 16) & 255; g += (p >> 8) & 255; b += p & 255; }
        float n = px.length, fr = r / n, fg = g / n, fb = b / n, max = Math.max(1f, Math.max(fr, Math.max(fg, fb))), k = 28f / max;
        return channel(fr * k) << 16 | channel(fg * k) << 8 | channel(fb * k);
    }

    private static int channel(float v) { return Math.max(8, Math.min(30, Math.round(v))); }

    static int alpha(float a, int rgb) { return Math.round(a * 255) << 24 | (rgb & 0xFFFFFF); }

    /** the shade over the photo, top to bottom, at SHADE_AT: the words at the top and the cards read on it; the middle is the photo itself, in both modes */
    static final float[] SHADE_AT = {0f, 0.26f, 0.52f, 1f};
    static final float SHADE_TOP = 0.38f;
    static int[] shade(int tint, float top) { return new int[] {alpha(top, tint), alpha(0f, tint), alpha(0f, tint), alpha(0.78f, tint)}; }

    // ---- the words at the top (the date and the greeting): white on the shade, or dark where the sky is pale (fog, a bright noon), decided by measuring

    /** the dark ink, the digits' own over a pale scene (CouchClock) */
    static final int INK = 0x1B2126;
    /** the least contrast of those words with what is behind them; the greeting is a little see-through, so white is asked for a little more */
    static final float CONTRAST = 4.5f, CONTRAST_WHITE = 4.9f;

    /** a colour's own light, 0 to 1 (WCAG) */
    static float lum(int rgb) { return 0.2126f * linear((rgb >> 16) & 255) + 0.7152f * linear((rgb >> 8) & 255) + 0.0722f * linear(rgb & 255); }
    private static float linear(int c) { float v = c / 255f; return v <= 0.03928f ? v / 12.92f : (float) Math.pow((v + 0.055f) / 1.055f, 2.4f); }
    static float contrast(float a, float b) { return (Math.max(a, b) + 0.05f) / (Math.min(a, b) + 0.05f); }

    /** where those words are (px of 1920 x 1080): the date in the middle, the greeting at the start side; {left, right}, both between WORDS_TOP and WORDS_END */
    static final int WORDS_TOP = 54, WORDS_END = 98;
    static int[][] words(boolean rtl) { return new int[][] {{660, 1260}, rtl ? new int[] {1220, 1920 - SIDE} : new int[] {SIDE, 700}}; }

    /** the least contrast the words have over the photo ({@code px}, w x h, the whole screen) under a top shade of {@code top}: white ones, or dark ones; one pixel in twenty may be worse */
    static float reads(int[] px, int w, int h, int tint, boolean rtl, boolean dark, float top) {
        float least = 21f, ink = dark ? lum(INK) : 1f;
        for (int[] box : words(rtl)) {
            int x0 = box[0] * w / 1920, x1 = Math.max(x0 + 1, box[1] * w / 1920), y0 = WORDS_TOP * h / 1080, y1 = Math.max(y0 + 1, (WORDS_END * h + 1079) / 1080), n = 0;
            float[] l = new float[(x1 - x0) * (y1 - y0)];
            for (int y = y0; y < y1; y++) {
                float a = top * Math.max(0f, 1f - (y + 0.5f) / h / SHADE_AT[1]);
                for (int x = x0; x < x1; x++) {
                    int p = px[y * w + x];
                    l[n++] = lum(mix(p >> 16, tint >> 16, a) << 16 | mix(p >> 8, tint >> 8, a) << 8 | mix(p, tint, a));
                }
            }
            java.util.Arrays.sort(l);
            least = Math.min(least, contrast(ink, l[dark ? n / 20 : n - 1 - n / 20]));
        }
        return least;
    }

    private static int mix(int under, int over, float a) { return Math.round((under & 255) * (1 - a) + (over & 255) * a); }

    /** the ink of the words at the top and how strong the shade behind them is, for this photo: {1 dark or 0 white, the shade's strength at the very top} */
    static float[] top(int[] px, int w, int h, int tint, boolean rtl) {
        if (px == null || px.length < w * h || reads(px, w, h, tint, rtl, false, SHADE_TOP) >= CONTRAST_WHITE) return new float[] {0, SHADE_TOP};   // as the approved pictures
        if (reads(px, w, h, tint, rtl, true, 0f) >= CONTRAST) return new float[] {1, 0f};   // a pale sky: dark words on the sky itself
        float a = SHADE_TOP;
        while (a < 0.95f && reads(px, w, h, tint, rtl, false, a) < CONTRAST_WHITE) a += 0.03f;   // half sky, half rock: white, on as much more shade as it takes
        return new float[] {0, Math.min(0.95f, a)};
    }

    /** which button of the row stays while it is closed: {@code only} while it is there, else the first main one, else the first there is; -1 only for a row with none */
    static int stays(boolean[] there, boolean[] main, int only) {
        if (only >= 0 && there[only]) return only;
        int first = -1;
        for (int i = 0; i < there.length; i++) {
            if (!there[i]) continue;
            if (main[i]) return i;
            if (first < 0) first = i;
        }
        return first;
    }

    /** the space the open row of buttons keeps over the digits, and how far up it moves for it: {@code foot} the row's lowest line, {@code top} the digits' own, {@code beside} how much of the width they share (px of 1080) */
    static final int ROW_AIR = 12;
    static float rowLift(float foot, float top, float beside) { return beside <= 0 ? 0f : Math.max(0f, foot + ROW_AIR - top) * Math.min(1f, beside / 60f); }

    // ---- more cards than places (the page's couchPlaces and couchRow are the same two lines; tests/couch_plan_test.py compares them)

    /** how many cards fit in {@code width} px of 1080 */
    static int places(float width, int n) { return Math.max(1, Math.min(n, Math.min(3, n > 1 ? Math.round((width + CARD_GAP) / (497.33f + CARD_GAP)) : 1))); }

    /** is card {@code i} of {@code n} on the screen, with {@code k} places at turn {@code turn}? The ones over take turns in the last place */
    static boolean shown(int i, int n, int k, int turn) { return n <= k || i < k - 1 || i == k - 1 + turn % (n - k + 1); }

    static final int CARD = 0, TRAY = 1, ROUND = 2;

    /** the glass over the blurred scene: a card, the tray, the round button; light: the same picture with lighter glass, never a white wash over the photo */
    static int fill(int kind, int tint, boolean light) {
        if (light) return kind == CARD ? 0xC7FFFFFF : kind == TRAY ? 0x73FFFFFF : 0xB8FFFFFF;
        return alpha(kind == CARD ? 0.5f : kind == TRAY ? 0.46f : 0.42f, tint);
    }

    /** a weak TV: the same glass with no picture behind it, so a little stronger */
    static int flat(int kind, int tint, boolean light) {
        if (light) return kind == CARD ? 0xD9FFFFFF : kind == TRAY ? 0x80FFFFFF : 0xCCFFFFFF;
        return alpha(kind == CARD ? 0.62f : 0.56f, tint);
    }

    static int line(boolean light) { return light ? 0x66FFFFFF : 0x21FFFFFF; }

    /** the tray's own two tiles, settings and all apps */
    static int tile(boolean light) { return light ? 0x2416141C : 0x21FFFFFF; }

    /** a card's words: the strong line, and the label and the side lines */
    static int ink(boolean light) { return light ? 0xFF16141C : 0xFFFFFFFF; }
    static int soft(boolean light) { return light ? 0xC716141C : 0xD1FFFFFF; }
}
