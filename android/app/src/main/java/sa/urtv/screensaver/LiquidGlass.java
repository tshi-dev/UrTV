package sa.urtv.screensaver;

/**
 * «زجاج البطاقات» (R-1420, the owner's yes of 29 Dec): the cards' glass in three levels, dark, clear and liquid, one setting for the cards of every look. No Android in here: a small copy of
 * the photo goes in and a small picture of each card comes out, made ONCE on a thread when the photo, the level or a card's place changes, then only shown, scaled up. Nothing is worked out
 * per frame, no live effect and no gradient of the graphics chip (R-1127, R-1144), so Android 5 shows the same glass as Android 14.
 *
 * <p>In this order, as in the picture he chose: the photo blurred, bent inwards within {@link #EDGE} px of the card's edge, its colours and light set, a thin white tint, then a soft light at
 * the edges (no line). White words always read: the light behind each card is measured and taken down until they do ({@link #MOST}), over snow and a white sky as well.
 *
 * <p>This file is the SAME in both apps (only the package line differs): tests/liquid_glass_test.py fails when the two copies differ.
 */
public final class LiquidGlass {
    private LiquidGlass() { }

    public static final int DARK = 0, CLEAR = 1, LIQUID = 2;

    /** the small copy of the screen the glass is made from; every size below is in px of the 1080p screen */
    public static final int W = 480, H = 270;
    /** one px of a card's picture is this many of the screen: nothing in the glass is finer */
    static final int STEP = 4;
    /** how far in from the edge the photo is bent */
    static final float EDGE = 46;
    /** the most light (WCAG luminance) the glass may have where words stand: white, the quiet words and the words on a lit row all read at 4.5 to 1 */
    static final double MOST = 0.1165;
    /** the glass is let brighter towards its edge, where no word stands: free up to the first, held from the second */
    static final float FREE = 4, HELD = 18;

    /** by level: the blur (a box's radius at 480 x 270, three passes: 22, 14 and 6 px), the colours' strength, the light, the bend and the edge's light, the tint at its three stops */
    private static final int[] BLUR = {5, 3, 1};
    private static final float[] SAT = {1.2f, 1.4f, 1.5f}, LIGHT = {.46f, .66f, .80f}, BEND = {0, 70, 130}, RIM = {.10f, .38f, .62f};
    private static final float[][] TINT = {{.10f, .03f, .06f}, {.14f, .03f, .08f}, {.15f, .02f, .09f}};

    /** a card's side in px of its picture */
    public static int size(float px1080) { return Math.max(2, Math.round(px1080 / STEP)); }

    /** the screen's small copy ({@code w x h}, ARGB; it is changed) blurred, with this level's colours and light; the cards are cut out of it */
    public static int[] sheet(int[] px, int w, int h, int level) {
        GlassStyle.blur(px, w, h, BLUR[level]);
        float s = SAT[level], k = LIGHT[level];
        // saturate() of CSS, then brightness()
        float rr = (.213f + .787f * s) * k, rg = (.715f - .715f * s) * k, rb = (.072f - .072f * s) * k;
        float gr = (.213f - .213f * s) * k, gg = (.715f + .285f * s) * k, bb = (.072f + .928f * s) * k;
        for (int i = 0; i < px.length; i++) {
            int p = px[i], r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
            px[i] = 0xFF000000 | byt(r * rr + g * rg + b * rb) << 16 | byt(r * gr + g * gg + b * rb) << 8 | byt(r * gr + g * rg + b * bb);
        }
        return px;
    }

    /**
     * One card's picture, {@code cw x ch} px, opaque and square: whoever draws it cuts the corners, so the glass, its light and the card share one box.
     * {@code l, t, r, b, radius}: the card on the screen, px of 1920 x 1080.
     */
    public static int[] card(int[] sheet, int w, int h, float l, float t, float r, float b, float radius, int level, int cw, int ch) {
        float bw = r - l, bh = b - t, sx = bw / cw, sy = bh / ch, kx = w / 1920f, ky = h / 1080f;
        float rad = Math.min(radius, Math.min(bw, bh) / 2), bend = BEND[level] / 2, rim = RIM[level];
        // the tint's fall, 155 degrees
        float dx = .4226f, dy = .9063f, len = bw * dx + bh * dy;
        float[] tint = TINT[level], raw = new float[cw * ch * 3], deep = new float[cw * ch];
        int[] count = new int[256];
        int seen = 0;
        for (int y = 0; y < ch; y++) for (int x = 0; x < cw; x++) {
            float px = (x + .5f) * sx, py = (y + .5f) * sy, in = -edge(px, py, 0, 0, bw, bh, rad);
            int i = y * cw + x;
            deep[i] = in;
            float fx = l + px, fy = t + py;
            if (bend > 0 && in < EDGE) {
                float m = 1 - Math.max(in, 0) / EDGE;
                m = m * m * m * bend;
                float gx = edge(px + 1, py, 0, 0, bw, bh, rad) - edge(px - 1, py, 0, 0, bw, bh, rad), gy = edge(px, py + 1, 0, 0, bw, bh, rad) - edge(px, py - 1, 0, 0, bw, bh, rad);
                float g = (float) Math.sqrt(gx * gx + gy * gy);
                if (g > 0) { fx -= gx / g * m; fy -= gy / g * m; }
            }
            sample(sheet, w, h, fx * kx - .5f, fy * ky - .5f, raw, i * 3);
            float at = ((px - bw / 2) * dx + (py - bh / 2) * dy) / len + .5f;
            float a = at < .45f ? tint[0] + (tint[1] - tint[0]) * at / .45f : tint[1] + (tint[2] - tint[1]) * (at - .45f) / .55f;
            white(raw, i * 3, a);
            if (in >= HELD) { count[Math.min(255, (int) (light(raw, i * 3) * 256))]++; seen++; }
        }
        // the card's own light: what its brightest part has (all but a twentieth). Too much for the words: the whole piece is taken down together, so the photo keeps its forms in it
        double bright = 0;
        for (int k = 255, over = 0; k >= 0 && seen > 0; k--) { over += count[k]; if (over * 20 >= seen) { bright = (k + 1) / 256d; break; } }
        float down = bright > KNEE ? (float) Math.pow(KNEE / bright, 1 / 2.2) : 1;
        int[] out = new int[cw * ch];
        for (int y = 0; y < ch; y++) for (int x = 0; x < cw; x++) {
            int i = y * cw + x, j = i * 3;
            float px = (x + .5f) * sx, py = (y + .5f) * sy;
            raw[j] *= down; raw[j + 1] *= down; raw[j + 2] *= down;
            // the edges' light, each a soft one from outside the card: from above, less from below, a little all round
            white(raw, j, rim * out((-edge(px, py, -24, 0, bw + 24, bh + 48, rad + 24)) / 15));
            white(raw, j, rim * .6f * out((-edge(px, py, -24, -46, bw + 24, bh + 2, rad + 24)) / 14));
            white(raw, j, rim * .18f * out(deep[i] / 12));
            double have = light(raw, j);
            if (have > KNEE) {
                double held = KNEE + (MOST - KNEE) * (1 - Math.exp(-(have - KNEE) / (MOST - KNEE)));
                float in = Math.max(0, Math.min(1, (deep[i] - FREE) / (HELD - FREE))), f = 1 + ((float) Math.pow(held / have, 1 / 2.2) - 1) * in;
                raw[j] *= f; raw[j + 1] *= f; raw[j + 2] *= f;
                if (in >= 1) for (int k = 0; k < 8 && light(raw, j) > MOST; k++) { raw[j] *= .985f; raw[j + 1] *= .985f; raw[j + 2] *= .985f; }   // 2.2 is only near the screen's own curve
            }
            out[i] = 0xFF000000 | byt(raw[j]) << 16 | byt(raw[j + 1]) << 8 | byt(raw[j + 2]);
        }
        return out;
    }

    /** from here up the light is held back, softly, so no edge shows where it starts */
    private static final double KNEE = MOST * .8;

    /** a picture's mean colour within a part of it (0 to 1): the ground under a crest */
    public static int mean(int[] card, int cw, int ch, float l, float t, float r, float b) {
        int x0 = Math.max(0, Math.min(cw - 1, (int) (l * cw))), x1 = Math.max(x0 + 1, Math.min(cw, Math.round(r * cw))), y0 = Math.max(0, Math.min(ch - 1, (int) (t * ch))), y1 = Math.max(y0 + 1, Math.min(ch, Math.round(b * ch)));
        long r1 = 0, g1 = 0, b1 = 0;
        int n = (x1 - x0) * (y1 - y0);
        for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) { int p = card[y * cw + x]; r1 += p >> 16 & 255; g1 += p >> 8 & 255; b1 += p & 255; }
        return 0xFF000000 | (int) (r1 / n) << 16 | (int) (g1 / n) << 8 | (int) (b1 / n);
    }

    /** a picture's colours in {@code across x down} pieces, each as six hex digits, row by row: what a page is told of the ground (glassGround in template.html) */
    public static String grounds(int[] card, int cw, int ch, int across, int down) {
        char[] s = new char[across * down * 6];
        for (int y = 0, i = 0; y < down; y++) for (int x = 0; x < across; x++) {
            int m = mean(card, cw, ch, x / (float) across, y / (float) down, (x + 1f) / across, (y + 1f) / down);
            for (int b = 20; b >= 0; b -= 4) s[i++] = "0123456789abcdef".charAt(m >> b & 15);
        }
        return new String(s);
    }

    /** how far a point is outside a rounded box (inside: below 0) */
    private static float edge(float x, float y, float l, float t, float r, float b, float rad) {
        float qx = Math.abs(x - (l + r) / 2) - ((r - l) / 2 - rad), qy = Math.abs(y - (t + b) / 2) - ((b - t) / 2 - rad);
        float ox = Math.max(qx, 0), oy = Math.max(qy, 0);
        return (float) Math.sqrt(ox * ox + oy * oy) + Math.min(Math.max(qx, qy), 0) - rad;
    }

    private static final float[] TAIL = new float[161];   // the tail of the bell curve, -4 to 4 in twentieths
    private static final float[] LIN = new float[256];
    static {
        double sum = 0, step = .05;
        for (int i = 160; i >= 0; i--) { TAIL[i] = (float) sum; double x = -4 + (i - .5) * step; sum += Math.exp(-x * x / 2) * step / Math.sqrt(2 * Math.PI); }
        for (int i = 0; i < 256; i++) { double v = i / 255d; LIN[i] = (float) (v <= .03928 ? v / 12.92 : Math.pow((v + .055) / 1.055, 2.4)); }
    }

    /** a blurred shadow's strength {@code d} deviations inside its edge */
    private static float out(float d) { return TAIL[Math.max(0, Math.min(160, Math.round((d + 4) * 20)))]; }

    private static void white(float[] c, int i, float a) { for (int k = i; k < i + 3; k++) c[k] += (255 - c[k]) * a; }

    private static double light(float[] c, int i) { return .2126 * lin(c[i]) + .7152 * lin(c[i + 1]) + .0722 * lin(c[i + 2]); }

    private static float lin(float v) {
        if (v <= 0) return 0;
        if (v >= 255) return 1;
        int i = (int) v;
        return LIN[i] + (LIN[i + 1] - LIN[i]) * (v - i);
    }

    private static void sample(int[] s, int w, int h, float x, float y, float[] to, int at) {
        x = Math.max(0, Math.min(w - 1.001f, x));
        y = Math.max(0, Math.min(h - 1.001f, y));
        int x0 = (int) x, y0 = (int) y, i = y0 * w + x0, a = s[i], b = s[i + 1], c = s[i + w], d = s[i + w + 1];
        float fx = x - x0, fy = y - y0;
        for (int k = 0, sh = 16; k < 3; k++, sh -= 8) {
            float top = (a >> sh & 255) * (1 - fx) + (b >> sh & 255) * fx, low = (c >> sh & 255) * (1 - fx) + (d >> sh & 255) * fx;
            to[at + k] = top * (1 - fy) + low * fy;
        }
    }

    private static int byt(float v) { return v <= 0 ? 0 : v >= 255 ? 255 : Math.round(v); }
}
