package sa.urtv.home;

/**
 * 4.4 the look «tvOS», whole (the owner's «yes» on three pictures, 22 Dec 2026; docs/design/LAYOUT.md §11): the photo or the scene, one card at a time and large,
 * square icons in one glass tray and the rest of the apps a step down (R-1494: they were wide tiles). The numbers are px of the 1920 x 1080 screen (CouchPlan.px scales them by its height) and are
 * the approved pictures' own; the shade behind the words is measured on the photo. No Android in here: tests/TvosPlanRun.java checks it. The other looks use none of it.
 */
final class TvosPlan {
    private TvosPlan() { }

    static final int SIDE = 122, TOP = 54, BAR = 76;
    // ---- the top: the temperature at the start side, the clock and the one button at the end side
    static final int TEMP = 38, SKY = 26, PILL_PAD = 28, PILL_GAP = 16, CLOCK = 32, CLOCK_GAP = 18;
    static final float CITY = 0.75f;
    // ---- the card's place (the page's #hero=1 draws its words in it) and the dots under it
    static final int CARD_TOP = 316, CARD_W = 1000, CARD_H = 388, CARDS = 3;
    static final int DOTS_TOP = 716, DOT = 9, DOT_ON = 26, DOT_GAP = 12, DOT_REST = 0x6BFFFFFF;
    // ---- the tray (R-1494, the owner on his TV: square, not rectangular): nine whole icons from edge to edge (9 x 148 + 8 x 36 + 2 x 28 = 1676), each the glass bar's own smooth square;
    // fewer favourites: the tray is as wide as they are, in the middle. The other apps' first row begins at ROW2_TOP, in the same cells
    static final int TILE = 148, TILE_GAP = 36, TILES = 9;
    static final int TRAY_TOP = 752, TRAY_H = 200, TRAY_X = 28, TRAY_RADIUS = 36, TRAY_BOTTOM = 1080 - TRAY_TOP - TRAY_H, ROW2_TOP = 988;
    /** «مكان جلوسك»: as many whole icons in the same tray, ten smaller (every favourite there can be) or eight larger; the tray, the card and the row under it stay where they are */
    static int tiles() { return CouchPlan.sit < 1f ? 10 : CouchPlan.sit > 1f ? 8 : TILES; }
    static int tile() { return CouchPlan.sit < 1f ? 126 : CouchPlan.sit > 1f ? 164 : TILE; }
    static int tileGap() { return CouchPlan.sit < 1f ? 40 : CouchPlan.sit > 1f ? 44 : TILE_GAP; }
    static float trayY() { return (TRAY_H - tile()) / 2f; }
    /** the smooth square's corner, as the glass bar's (FavBar.GLASS_CORNER); its picture is made once, as large as it is ever drawn */
    static float tileRadius() { return tile() * CORNER; }
    static final float CORNER = 0.24f;
    static final int ART = 188;
    /** «كمّل المشاهدة»: a film's picture is wide, so its cards are, from the same edge to the same edge */
    static int wides() { return CouchPlan.sit < 1f ? 7 : CouchPlan.sit > 1f ? 5 : 6; }
    static int wideW() { return CouchPlan.sit < 1f ? 205 : CouchPlan.sit > 1f ? 276 : 240; }
    static int wideGap() { return CouchPlan.sit < 1f ? 30 : CouchPlan.sit > 1f ? 60 : 36; }
    /** the focused app's name under its icon in the rows below: how far it may stand out on each side */
    static final int NAME_OUT = 90;
    static final float FOCUS = 1.14f;
    static final long FOCUS_MS = 240, TURN_MS = 12_000, FADE_MS = 350;
    static final int NAME_GAP = 3, NAME_BACK = 0x7308080E, ROW_GAP = 18;

    // ---- the shade: the approved pictures' two gradients, black with a breath of blue

    static final int TINT = 0x08080E;
    /** from the start side (the right in Arabic) to SIDE_TO of the width */
    static final float SIDE_A = 0.74f, SIDE_TO = 0.62f;
    /** from the top to TOP_TO of the height, and from FOOT_FROM to the bottom */
    static final float TOP_A = 0.28f, TOP_TO = 0.20f, FOOT_A = 0.62f, FOOT_FROM = 0.50f;

    /** how dark the two gradients are together at (x, y), both 0 to 1 across the screen */
    static float shade(float x, float y, boolean rtl) {
        float in = rtl ? 1f - x : x, side = in >= SIDE_TO ? 0f : SIDE_A * (1f - in / SIDE_TO);
        float v = y < TOP_TO ? TOP_A * (1f - y / TOP_TO) : y > FOOT_FROM ? FOOT_A * (y - FOOT_FROM) / (1f - FOOT_FROM) : 0f;
        return 1f - (1f - side) * (1f - v);
    }

    /** the photo (w x h px, the whole screen) as it is under them */
    static int[] shaded(int[] px, int w, int h, boolean rtl) {
        int[] out = new int[px.length];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) out[y * w + x] = mix(px[y * w + x], TINT, shade((x + 0.5f) / w, (y + 0.5f) / h, rtl));
        return out;
    }

    // ---- the words over a bright photo: as much more dark behind them, and only there, as it takes

    /** the least contrast of words (WCAG), and of a mark (the dots, the button's sign); asked for a little more: these small sums do not see the finest grain of a photo */
    static final float WORDS = 4.5f, WORDS_ASK = 5.2f, MARK_ASK = 3.3f;

    /** one line of words: its box {left, top, right, bottom} in px of 1920 x 1080, how opaque its white is, and the contrast it asks for */
    static final class Line {
        final float l, t, r, b, white, ask;
        Line(float l, float t, float r, float b, float white, float ask) { this.l = l; this.t = t; this.r = r; this.b = b; this.white = white; this.ask = ask; }
        @Override public boolean equals(Object o) {
            if (!(o instanceof Line)) return false;
            Line x = (Line) o;
            return Math.abs(l - x.l) < 2 && Math.abs(t - x.t) < 2 && Math.abs(r - x.r) < 2 && Math.abs(b - x.b) < 2 && white == x.white && ask == x.ask;
        }
        @Override public int hashCode() { return 1; }
    }

    /** white words, {@code white} opaque, over a pixel */
    static float reads(int under, float white) { return CouchPlan.contrast(CouchPlan.lum(mix(under, 0xFFFFFF, white)), CouchPlan.lum(under)); }

    /** how much of TINT the pixels behind one line need (0: none): one pixel in twenty may be worse, as the eye reads a line and not a point. {@code seen}: already under the gradients */
    static float need(int[] seen, int w, int h, Line n) {
        int x0 = clamp((int) (n.l * w / 1920), w - 1), x1 = Math.max(x0 + 1, clamp((int) Math.ceil(n.r * w / 1920), w)), y0 = clamp((int) (n.t * h / 1080), h - 1), y1 = Math.max(y0 + 1, clamp((int) Math.ceil(n.b * h / 1080), h));
        int c = 0;
        long[] by = new long[(x1 - x0) * (y1 - y0)];
        for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) { int p = seen[y * w + x] & 0xFFFFFF; by[c++] = (long) (CouchPlan.lum(p) * 1e6f) << 24 | p; }
        java.util.Arrays.sort(by);
        int p = (int) (by[c - 1 - c / 20] & 0xFFFFFF);
        for (int k = 0; k <= 45; k++) if (reads(mix(p, TINT, k * 0.02f), n.white) >= n.ask) return k * 0.02f;
        return 0.92f;
    }

    /** how long the three fades are (px of 1080, and as much more as they are dark): from the start side past the words' end, from the top past the clock, from the foot past the dots */
    static final int SIDE_FADE = 700, TOP_FADE = 400, FOOT_FADE = 260, FADE_MORE = 420;

    /**
     * the dark that the words still need over the two gradients, as alphas (0 to 255) of TINT over the screen, w x h; null when they need none (the approved pictures).
     * Never a spot behind a word: one wide fade from the start side as far as the words go, one from the top for the clock, one from the foot for the dots, each as dark
     * as its darkest line asks and even all along, so there is no edge to see.
     */
    static byte[] patches(int[] seen, int w, int h, Line[] lines) {
        float top = 0f, topTo = 0f, foot = 0f, footFrom = 1080f;
        for (Line n : lines) {
            float need = clock(n) || mark(n) ? need(seen, w, h, n) : 0f;
            if (need <= 0f) continue;
            if (clock(n)) { top = Math.max(top, need); topTo = Math.max(topTo, n.b + 8); }
            else { foot = Math.max(foot, need); footFrom = Math.min(footFrom, n.t - 8); }
        }
        float[] down = new float[h];
        for (int y = 0; y < h; y++) {
            float py = (y + 0.5f) * 1080 / h;
            down[y] = 1f - (1f - top * fade(py - topTo, TOP_FADE + FADE_MORE * top)) * (1f - foot * fade(footFrom - py, FOOT_FADE + FADE_MORE * foot));
        }
        int[] under = seen;
        if (top > 0f || foot > 0f) {
            under = new int[seen.length];
            for (int i = 0; i < seen.length; i++) under[i] = mix(seen[i], TINT, down[i / w]);
        }
        float side = 0f, reach = 0f;
        boolean right = false;
        for (Line n : lines) {
            if (clock(n) || mark(n)) continue;
            float need = need(under, w, h, n);
            if (need <= 0f) continue;
            right = n.l + n.r > 1920;
            side = Math.max(side, need);
            reach = Math.max(reach, (right ? 1920 - n.l : n.r) + 14);
        }
        if (top <= 0f && foot <= 0f && side <= 0f) return null;
        byte[] out = new byte[w * h];
        for (int x = 0; x < w; x++) {
            float px = (x + 0.5f) * 1920 / w, across = side * fade((right ? 1920 - px : px) - reach, SIDE_FADE + FADE_MORE * side);
            for (int y = 0; y < h; y++) out[y * w + x] = (byte) Math.round(255 * (1f - (1f - across) * (1f - down[y])));
        }
        return out;
    }

    /** the dots, by what they ask (4.4 «صور ليلية» asks more: TvosHome.measure) */
    private static boolean mark(Line n) { return n.ask == MARK_ASK || n.ask == MARK_ASK * CouchPlan.NIGHT_ASK; }

    /** the clock's line, in the bar at the top */
    private static boolean clock(Line n) { return n.b < TOP + BAR + 10; }

    /** whole up to 0, then softly to nothing at {@code to} */
    private static float fade(float d, float to) { float u = Math.max(0f, Math.min(1f, d / to)); return 1f - u * u * (3f - 2f * u); }

    // ---- the glass

    static final int CARD = CouchPlan.CARD, TRAY = CouchPlan.TRAY, ROUND = CouchPlan.ROUND, PILL = 3;

    /** R-1024: the words of the one large card are the page's own, white over the photo in the light too: the glass that comes under them with the focus stays the dark look's */
    static boolean light(int kind, boolean light) { return light && kind != CARD; }

    /** white over the blurred photo; light: the same picture with whiter glass and dark words on it */
    static int fill(int kind, boolean light) { return light ? kind == TRAY ? 0x73FFFFFF : 0xC7FFFFFF : 0x29FFFFFF; }
    /** a weak TV: no picture behind it, so a flat tint */
    static int flat(int kind, boolean light) { return light ? kind == TRAY ? 0x80FFFFFF : 0xD9FFFFFF : 0x8020202A; }
    static int line(boolean light) { return light ? 0x66FFFFFF : 0x42FFFFFF; }
    static int ink(boolean light) { return light ? 0xFF16141C : 0xFFFFFFFF; }

    /** how much of TINT lies under a pane's fill so that the words on it read ({@code seen}: what is behind the pane, w x h of the whole screen; {@code box}: px of 1920 x 1080) */
    static float under(int[] seen, int w, int h, float[] box, int fill, float white, float ask) {
        if (seen == null) return 0f;
        for (int k = 0; k <= 45; k++) {
            float a = k * 0.02f;
            if (least(seen, w, h, box, a, fill, white) >= ask) return a;
        }
        return 0.9f;
    }

    private static float least(int[] seen, int w, int h, float[] box, float a, int fill, float white) {
        int x0 = clamp((int) (box[0] * w / 1920), w - 1), x1 = Math.max(x0 + 1, clamp((int) Math.ceil(box[2] * w / 1920), w)), y0 = clamp((int) (box[1] * h / 1080), h - 1), y1 = Math.max(y0 + 1, clamp((int) Math.ceil(box[3] * h / 1080), h));
        float[] all = new float[(x1 - x0) * (y1 - y0)];
        int n = 0;
        for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) all[n++] = reads(mix(mix(seen[y * w + x], TINT, a), fill, (fill >>> 24) / 255f), white);
        java.util.Arrays.sort(all);
        return all[n / 20];
    }

    /** half the size, each pixel the brightest of its four: the copy the words are measured on, so that snow or foam finer than the copy still counts */
    static int[] brightest(int[] px, int w2, int h2) {
        int w = w2 / 2, h = h2 / 2;
        int[] out = new int[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            float most = -1f;
            for (int k = 0; k < 4; k++) {
                int p = px[(y * 2 + k / 2) * w2 + x * 2 + k % 2];
                float l = CouchPlan.lum(p & 0xFFFFFF);
                if (l > most) { most = l; out[y * w + x] = p; }
            }
        }
        return out;
    }

    /** the blurred copy's colours a step richer, as the approved glass (saturate 1.5) */
    static int rich(int p) {
        float r = (p >> 16) & 255, g = (p >> 8) & 255, b = p & 255, l = 0.213f * r + 0.715f * g + 0.072f * b;
        return 0xFF000000 | c8(l + (r - l) * 1.5f) << 16 | c8(l + (g - l) * 1.5f) << 8 | c8(l + (b - l) * 1.5f);
    }

    // ---- the dots

    /** the dots for {@code n} cards, card {@code at} showing, the first at the start side: {left, width} of each (px of 1920), in the cards' order */
    static int[][] dots(int n, int at, boolean rtl) {
        int w = n * DOT + (DOT_ON - DOT) + (n - 1) * DOT_GAP, x = (1920 - w) / 2;
        int[][] out = new int[n][];
        for (int k = 0; k < n; k++) {
            int i = rtl ? n - 1 - k : k, d = i == at ? DOT_ON : DOT;
            out[i] = new int[] {x, d};
            x += d + DOT_GAP;
        }
        return out;
    }

    /** R-1130: more than seven cards are seven dots, each for its share of them, as the page's are (setDots): {how many dots, which is on} */
    static int[] few(int n, int at) { int k = Math.min(n, 7); return new int[] {k, n < 1 ? 0 : at * k / n}; }

    /** may the card change by itself now: more than one, the home in front, Android's animations on, no focus on it, and nobody pressed a key for as long as a turn */
    static boolean turns(int cards, boolean front, boolean animations, boolean focused, long sinceKey) { return cards > 1 && front && animations && !focused && sinceKey >= TURN_MS; }

    /** two see-through colours laid on each other as one (ARGB) */
    static int over(int under, int over) {
        float u = (under >>> 24) / 255f, o = (over >>> 24) / 255f, a = o + u * (1 - o);
        return a <= 0f ? 0 : Math.round(a * 255) << 24 | mix(under & 0xFFFFFF, over & 0xFFFFFF, o / a);
    }

    static int mix(int under, int over, float a) {
        return Math.round(((under >> 16) & 255) * (1 - a) + ((over >> 16) & 255) * a) << 16 | Math.round(((under >> 8) & 255) * (1 - a) + ((over >> 8) & 255) * a) << 8 | Math.round((under & 255) * (1 - a) + (over & 255) * a);
    }
    private static int clamp(int v, int most) { return Math.max(0, Math.min(most, v)); }
    private static int c8(float v) { return Math.max(0, Math.min(255, Math.round(v))); }
}
