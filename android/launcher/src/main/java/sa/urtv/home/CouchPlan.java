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
    /** «مكان جلوسك»: the icon in the same tray (up to 1.13: the grown one with its ring still stands inside it), the room over and under it, and how far the focus lifts it */
    static volatile float sit = 1f;   // SitSize.things, as FavBar.sit
    static int icon() { return sit == 1f ? ICON : Math.round(ICON * Math.min(1.13f, sit)); }
    static float trayY() { return (TRAY_H - icon()) / 2f; }
    static int lift() { return Math.min(LIFT, (int) ((TRAY_H - icon() * FOCUS) / 2) - RING); }
    static final int LIFT = 8, RING = 4, NAME = 22, NAME_GAP = 5, NAME_W = 900, NAME_H = 48;
    static final long FOCUS_MS = 240;

    // ---- the cards
    static final int CARD_H = 128, CARD_GAP = 28, CARD_RADIUS = 28, CARD_BOTTOM = 242, CARDS = 3;

    /** «الوضع البسيط»: the team's match, one line in its own small glass where the cards would be */
    static final int LINE = 30, LINE_H = 64;
    /** where the free band between the clock and the apps ends on a screen of {@code h}: the focused icon's top, or the match's line */
    static int linesFoot(int h, boolean match) { return px(1080 - (match ? CARD_BOTTOM + 12 + LINE_H : TRAY_BOTTOM + TRAY_H - Math.round(trayY()) + lift() + Math.round(icon() * (FOCUS - 1) / 2)), h); }

    // ---- «ترتيب الشاشة» (the owner's «yes» on v-layouts, 22 Dec): where the look's cards are. A row (as it always was), one big card with the others as small
    // facts at its end, a column at the start side with the clock moved over, or none. Every number is the approved pictures' own
    static final String ROW = "row", ONE = "one", SIDES = "side", NONE = "none";
    static final String[] PLACES = {ROW, ONE, SIDES, NONE};
    static final int BIG_H = 168, BIG_RADIUS = 32, COL_W = 430, COL_TOP = 250, COL_GAP = 22, ASIDE = 260;

    static String place(String said) { for (String p : PLACES) if (p.equals(said)) return p; return ROW; }

    /** how far the clock and the date stand from the screen's middle (px of 1920): away from the column of cards */
    static int aside(String place, int cards, boolean rtl) { return SIDES.equals(place) && cards > 0 ? rtl ? -ASIDE : ASIDE : 0; }

    /** the page's box for {@code cards} cards in that place: {left, top, width, height}; {@code notice}: the notice's card is there too (in a row it has the last place, under a column its own) */
    static int[] page(String place, int cards, boolean notice, boolean rtl) {
        int p = Math.max(1, cards);
        if (SIDES.equals(place)) return new int[] {rtl ? 1920 - SIDE - COL_W : SIDE, COL_TOP, COL_W, p * CARD_H + (p - 1) * COL_GAP};
        boolean big = ONE.equals(place);
        int n = big ? notice ? 3 : 1 : Math.max(p, cards + (notice ? 1 : 0)), first = big ? notice ? 2 : 1 : p, h = big ? BIG_H : CARD_H;
        if (big && !notice) return new int[] {SIDE, 1080 - CARD_BOTTOM - h, WIDTH, h};
        int a = cardLeft(rtl ? first - 1 : 0, n, rtl), b = cardLeft(rtl ? 0 : first - 1, n, rtl) + card(n);
        return new int[] {a, 1080 - CARD_BOTTOM - h, b - a, h};
    }

    /** a card's own distance from the screen's bottom: the page's box stands {@code bottom} over it and is {@code height} tall, the card {@code top} down in it and {@code high} tall */
    static int under(int bottom, int height, int top, int high) { return bottom + height - top - high; }

    /** the notice's box beside {@code cards} cards */
    static int[] noticeBox(String place, int cards, boolean rtl) {
        boolean big = ONE.equals(place) && cards > 0;
        int n = SIDES.equals(place) ? 1 : big ? 3 : cards + 1, h = big ? BIG_H : CARD_H;
        return new int[] {cardLeft(n - 1, n, rtl), 1080 - CARD_BOTTOM - h, card(n), h};
    }

    /** the glass under the page's words, one box a card (the big one is one) */
    static int[][] panes(String place, int cards, boolean notice, boolean rtl) {
        if (cards <= 0) return new int[0][];
        int[] b = page(place, cards, notice, rtl);
        if (ONE.equals(place)) return new int[][] {b};
        int[][] out = new int[cards][];
        int n = cards + (notice ? 1 : 0);
        for (int i = 0; i < cards; i++) out[i] = SIDES.equals(place) ? new int[] {b[0], COL_TOP + i * (CARD_H + COL_GAP), COL_W, CARD_H} : new int[] {cardLeft(i, n, rtl), b[1], card(n), CARD_H};
        return out;
    }

    /** what the tray's width goes by: the cards that stand on it, edge to edge (tray()) */
    static int over(String place, int cards, boolean notice) {
        if (SIDES.equals(place)) return notice ? 1 : 0;
        return ONE.equals(place) && cards > 0 ? CARDS : cards + (notice ? 1 : 0);
    }

    // ---- the rows ▼ brings under the tray: between the look's two edges, whatever the tray's width; the page moves for them so that nothing is cut (R-776, R-777)
    static final int CELL_GAP = 24, ROWS_SAFE = 54, ROWS_FOOT = 320, ROW_TOP = 20, ROW_TITLE_GAP = 16, ROW_NAME_GAP = 18, ROW_NAME = 30, ROW_NAME_OUT = 40;

    /**
     * How far down the page goes for the row {@code at} of rows (each from its title's {@code top} to its cards' {@code foot} and its app's name's {@code bottom}), every number px of
     * a screen {@code h} tall: the nearest place where that row is whole inside the safe edges and nothing at the top is cut, neither a row's title or cards nor one of {@code over}
     * (the cards and the tray, {top, bottom}).
     */
    static int rowsY(int[][] over, int[] top, int[] foot, int[] bottom, int at, int h) {
        int safe = px(ROWS_SAFE, h), n = top.length, need = bottom[at] + safe - h;
        java.util.TreeSet<Integer> stops = new java.util.TreeSet<>();
        stops.add(bottom[n - 1] + safe - h);   // all of them, when they fit: the page goes no farther than its end
        for (int[] b : over) { stops.add(b[0] - safe); stops.add(b[1]); }
        for (int t : top) stops.add(t - safe);
        for (int y : stops) {
            if (y < need || y < 0) continue;
            boolean cut = false;
            for (int[] b : over) cut |= b[0] < y + safe / 3 && b[1] > y;
            for (int i = 0; i <= at; i++) cut |= top[i] < y + safe / 3 && (i == at ? bottom : foot)[i] > y;
            if (!cut) return y;
        }
        return Math.max(0, need);   // a screen too low for one row and its edges: its foot
    }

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
        int n = Math.max(1, icons), own = n * icon() + (n - 1) * ICON_GAP + 2 * TRAY_X;
        int w = cards >= 2 ? WIDTH : Math.min(WIDTH, own), gap = ICON_GAP;
        if (n > 1 && own < w) gap = Math.min(ICON_GAP_MAX, (w - 2 * TRAY_X - n * icon()) / (n - 1));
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
    static int pageCards(String place, int chosen, boolean notice) { return pageCards(chosen, notice && !SIDES.equals(place)); }   // the column keeps all its cards: the notice has a place of its own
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
    static int[] clockBox(int w, int h) { return clockBox(w, h, 0); }
    static int[] clockBox(int w, int h, int aside) {
        int half = px(380, h), top = px(CLOCK_TOP - 24, h), mid = w / 2 + px(aside, h);
        return new int[] {mid - half, top, mid + half, px(CLOCK_TOP + DIGIT + 12, h)};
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
    static float lum(int rgb) { return 0.2126f * LINEAR[(rgb >> 16) & 255] + 0.7152f * LINEAR[(rgb >> 8) & 255] + 0.0722f * LINEAR[rgb & 255]; }
    private static final float[] LINEAR = new float[256];
    static { for (int c = 0; c < 256; c++) { float v = c / 255f; LINEAR[c] = v <= 0.03928f ? v / 12.92f : (float) Math.pow((v + 0.055f) / 1.055f, 2.4f); } }
    /** 4.4 «صور ليلية»: its soft words need this much more from what is behind them than white ones do for the same contrast */
    static final float NIGHT_ASK = 1.05f / (lum(NightPics.INK) + 0.05f);
    static float contrast(float a, float b) { return (Math.max(a, b) + 0.05f) / (Math.min(a, b) + 0.05f); }

    /** where those words are (px of 1920 x 1080): the date in the middle, the greeting at the start side; {left, right}, both between WORDS_TOP and WORDS_END */
    static final int WORDS_TOP = 54, WORDS_END = 98;
    static int[][] words(boolean rtl) { return words(rtl, 0); }
    static int[][] words(boolean rtl, int aside) { return new int[][] {{660 + aside, 1260 + aside}, rtl ? new int[] {1220, 1920 - SIDE} : new int[] {SIDE, 700}}; }
    /**
     * R-1561, the clock in its letters' own shape (RoomPlan.natural): the digit ٨ (or 8) as high as this, half the width of all of them, and its top there (the highest and the lowest of all the
     * signs are then the picture's 184 and 440); with a scenery under it as much higher as it takes, never into the words
     */
    static final int NATURAL = 242, NATURAL_HALF = 440, NATURAL_TOP = 192, NATURAL_TOP_MIN = 158, FOOT_AIR = 10;
    /** {@code scenery}: the highest point of what is cut out in front of the tall digits (CouchDepth), 1080 when there is none */
    static int naturalTop(int scenery) { return Math.max(NATURAL_TOP_MIN, Math.min(NATURAL_TOP, scenery - FOOT_AIR - NATURAL)); }
    /** where the words are: with that clock all of them in the middle over it; {left, right} each, {top, end} last */
    static int[][] words(boolean rtl, int aside, boolean natural) {
        int[][] was = words(rtl, aside);
        return natural ? new int[][] {{580 + aside, 1340 + aside}, {54, 142}} : new int[][] {was[0], was[1], {WORDS_TOP, WORDS_END}};
    }

    /** the least contrast the words have over the photo ({@code px}, w x h, the whole screen) under a top shade of {@code top}: white ones, or dark ones; one pixel in twenty may be worse */
    static float reads(int[] px, int w, int h, int tint, boolean rtl, boolean dark, float top) { return reads(px, w, h, tint, rtl, dark, top, 0, false); }
    static float reads(int[] px, int w, int h, int tint, boolean rtl, boolean dark, float top, int aside, boolean natural) {
        float least = 21f, ink = dark ? lum(INK) : 1f;
        int[][] at = words(rtl, aside, natural);
        for (int b = 0; b < at.length - 1; b++) {
            int[] box = at[b], down = at[at.length - 1];
            int x0 = box[0] * w / 1920, x1 = Math.max(x0 + 1, box[1] * w / 1920), y0 = down[0] * h / 1080, y1 = Math.max(y0 + 1, (down[1] * h + 1079) / 1080), n = 0;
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
    static float[] top(int[] px, int w, int h, int tint, boolean rtl) { return top(px, w, h, tint, rtl, true, 1f, 0, false); }

    /** {@code dark}: dark words may be taken; over a sky that is made darker for the digits (sky()) they are white like the digits */
    private static float[] top(int[] px, int w, int h, int tint, boolean rtl, boolean dark, float ask, int aside, boolean natural) {
        if (px == null || px.length < w * h || reads(px, w, h, tint, rtl, false, SHADE_TOP, aside, natural) >= CONTRAST_WHITE * ask) return new float[] {0, SHADE_TOP};   // as the approved pictures
        if (dark && reads(px, w, h, tint, rtl, true, 0f, aside, natural) >= CONTRAST) return new float[] {1, 0f};   // a pale sky: dark words on the sky itself
        float a = SHADE_TOP;
        while (a < 0.95f && reads(px, w, h, tint, rtl, false, a, aside, natural) < CONTRAST_WHITE * ask) a += 0.03f;   // half sky, half rock: white, on as much more shade as it takes
        return new float[] {0, Math.min(0.95f, a)};
    }

    // ---- the digits over a bright sky: they stay white; the sky behind them goes darker and they a little whiter, as much as the scene needs and no more

    /** the least contrast of every part of every digit with what is behind it (a mark, not text: WCAG 1.4.11), and the digits' white at DIGIT_AT of their height */
    static final float DIGITS = 3f, DIGITS_ASK = 3.4f;   // asked for: a tenth more than wanted, what these small sums see too kindly (measured in the finished pictures)
    static final float[] DIGIT_AT = {0.08f, 0.48f, 0.86f};
    private static final float[] VEIL = {0.30f, 0.65f, 0.94f}, VEIL_FULL = {0.80f, 0.90f, 0.96f};
    /** the darker sky: whole down to the digits' foot, gone at DIM_END (px of 1080) */
    static final int DIM_FOOT = CLOCK_TOP + DIGIT, DIM_END = 720;
    private static final float DIM = 0.6f, SHADOW = 0.42f, SHADOW_FULL = 0.6f, SHADOW_EDGE = 0.25f;   // SHADOW_EDGE: what is left of the shadow right beside a stroke

    /** the white over the sky's own colours in the digits, at DIGIT_AT; {@code lift} 0: the approved pictures', 1: the most */
    private static final int PART_W = 56, PART_H = 40;
    static float veil(int i, float lift) { return VEIL[i] + (VEIL_FULL[i] - VEIL[i]) * lift; }
    static float shadow(float lift) { return SHADOW + (SHADOW_FULL - SHADOW) * lift; }
    /** how strong the scene's dark lies over the photo, under the digits */
    static float dim(float lift) { return DIM * lift; }
    static float dimAt(float y, float lift) { return dim(lift) * Math.max(0f, Math.min(1f, (DIM_END - y) / (DIM_END - DIM_FOOT))); }

    /** the photo ({@code px}, w x h, the whole screen) with that dark over it */
    static int[] dimmed(int[] px, int w, int h, int tint, float lift) {
        if (lift <= 0f) return px;
        int[] out = px.clone();
        for (int y = 0; y < h; y++) {
            float a = dimAt((y + 0.5f) * 1080 / h, lift);
            if (a <= 0f) break;
            for (int x = 0; x < w; x++) out[y * w + x] = over(px[y * w + x], tint, a);
        }
        return out;
    }

    private static int over(int p, int tint, float a) { return 0xFF000000 | mix(p >> 16, tint >> 16, a) << 16 | mix(p >> 8, tint >> 8, a) << 8 | mix(p, tint, a); }

    /** a digit's colour where the scene's blurred copy is {@code p} (CouchClock.fill), {@code u} of the way from its top to its foot */
    private static int digit(int p, float u, boolean pale, float lift) {
        if (pale) return over(INK, 0x2A3238, u);
        float r = (p >> 16) & 255, g = (p >> 8) & 255, b = p & 255, l = 0.213f * r + 0.715f * g + 0.072f * b;
        int c = bright(l + (r - l) * 1.25f) << 16 | bright(l + (g - l) * 1.25f) << 8 | bright(l + (b - l) * 1.25f);
        float a = u <= DIGIT_AT[0] ? veil(0, lift) : u >= DIGIT_AT[2] ? veil(2, lift) : u < DIGIT_AT[1]
                ? veil(0, lift) + (veil(1, lift) - veil(0, lift)) * (u - DIGIT_AT[0]) / (DIGIT_AT[1] - DIGIT_AT[0])
                : veil(1, lift) + (veil(2, lift) - veil(1, lift)) * (u - DIGIT_AT[1]) / (DIGIT_AT[2] - DIGIT_AT[1]);
        return over(c, 0xFFF7F3, a);
    }
    private static int bright(float v) { return Math.max(0, Math.min(255, Math.round(v * 0.62f + 78))); }

    /**
     * The least contrast any part of any digit has: the clock's whole width is looked at (every minute is somewhere in it), a small piece
     * (PART_W x PART_H) at a time. {@code glass}: the blurred copy the digits are filled with; {@code shade}: the top shade's strength, which lies over both.
     */
    static float digitsRead(int[] px, int[] glass, int w, int h, int tint, int top, boolean pale, float lift, float shade) { return digitsRead(px, glass, w, h, tint, top, pale, lift, shade, false, 0, false); }
    static float digitsRead(int[] px, int[] glass, int w, int h, int tint, int top, boolean pale, float lift, float shade, boolean night, int aside) { return digitsRead(px, glass, w, h, tint, top, pale, lift, shade, night, aside, false); }
    static float digitsRead(int[] px, int[] glass, int w, int h, int tint, int top, boolean pale, float lift, float shade, boolean night, int aside, boolean natural) {
        int half = natural ? NATURAL_HALF : 380, high = natural ? NATURAL : DIGIT;
        int x0 = (960 - half + aside) * w / 1920, x1 = (960 + half + aside) * w / 1920, y0 = top * h / 1080, y1 = Math.min(h, (top + high) * h / 1080), cols = x1 - x0, rows = y1 - y0;
        float[] ink = new float[cols * rows], sky = new float[cols * rows];
        for (int y = 0; y < rows; y++) {
            float at = (y + y0 + 0.5f) * 1080 / h, u = Math.max(0f, Math.min(1f, (at - top) / high)), dim = dimAt(at, lift), s = shade * Math.max(0f, 1f - at / 1080 / SHADE_AT[1]);
            for (int x = 0; x < cols; x++) {
                int i = (y + y0) * w + x + x0, back = over(over(px[i], tint, dim), pale ? 0xFFFFFF : tint, (pale ? 0.16f : shadow(lift)) * SHADOW_EDGE);
                ink[y * cols + x] = lum(over(night ? NightPics.INK : digit(glass[i], u, pale, lift), tint, s));
                sky[y * cols + x] = lum(over(back, tint, s));
            }
        }
        int pw = Math.max(1, PART_W * w / 1920), ph = Math.max(1, PART_H * h / 1080);
        float least = 21f;
        for (int y = 0; y + ph <= rows; y++) for (int x = 0; x + pw <= cols; x++) {
            float a = 0, b = 0;
            for (int j = 0; j < ph; j++) for (int i = 0; i < pw; i++) { int at = (y + j) * cols + x + i; a += ink[at]; b += sky[at]; }
            least = Math.min(least, contrast(a / (pw * ph), b / (pw * ph)));
        }
        return least;
    }

    /** a scene's three numbers at the top, for this photo: {how much the digits need (lift), the words' ink, the shade behind them} (top()) */
    static float[] sky(int[] px, int[] glass, int w, int h, int tint, int digitsTop, boolean pale, boolean rtl) { return sky(px, glass, w, h, tint, digitsTop, pale, rtl, false, 0, false); }
    /** {@code night}: 4.4 «صور ليلية», the digits and the words in the soft warm white, never dark */
    static float[] sky(int[] px, int[] glass, int w, int h, int tint, int digitsTop, boolean pale, boolean rtl, boolean night, int aside) { return sky(px, glass, w, h, tint, digitsTop, pale, rtl, night, aside, false); }
    static float[] sky(int[] px, int[] glass, int w, int h, int tint, int digitsTop, boolean pale, boolean rtl, boolean night, int aside, boolean natural) {
        for (int step = 0; ; step++) {
            float lift = step / 20f;
            float[] t = top(dimmed(px, w, h, tint, lift), w, h, tint, rtl, lift <= 0f && !night, night ? NIGHT_ASK : 1f, aside, natural);
            if (pale || step == 20 || glass == null || digitsRead(px, glass, w, h, tint, digitsTop, false, lift, t[1], night, aside, natural) >= DIGITS_ASK) return new float[] {lift, t[0], t[1]};
        }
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

    /**
     * R-1515: where the row stands and how large it is drawn, {size, top}: {@code strip} the foot of the adhan's strip over the top edge (0: none), {@code top} the digits' own, {@code beside}
     * how much of the width the row shares with them. With no strip as rowLift says; with it the row never reaches into it: it stands between the strip and the digits, smaller when it must.
     */
    static final int ROW_MIN = 48;
    static float[] row(float size, float up, float strip, float top, float beside) {
        if (strip <= 0) return new float[] {size, up - rowLift(up + size, top, beside)};
        float rest = Math.max(up, strip + 2);
        if (beside <= 0) return new float[] {size, rest};
        float room = top - strip, tight = Math.max(ROW_MIN, Math.min(size, room - 8)), u = Math.min(1f, beside / 60f);
        return new float[] {size + (tight - size) * u, rest + (Math.min(rest, strip + (room - tight) / 2) - rest) * u};
    }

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

    /** R-988: the same tile with no tray under it («الوضع البسيط»: it stands on the photo itself): in the light look a light one, so its dark gear is seen on a dark photo too */
    static int tile(boolean light, boolean bare) { return bare && light ? 0xD1F4F5F7 : tile(light); }

    /** a card's words: the strong line, and the label and the side lines */
    static int ink(boolean light) { return light ? 0xFF16141C : 0xFFFFFFFF; }
    static int soft(boolean light) { return light ? 0xC716141C : 0xD1FFFFFF; }
}
