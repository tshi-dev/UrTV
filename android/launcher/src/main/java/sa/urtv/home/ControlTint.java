package sa.urtv.home;

/**
 * R-1078 (the owner, 26 Dec 2026: «the green background is just disturbing ... maybe liquid glass»): the colours of the control centre's glass and of a
 * club's crest standing on it, with no Android in it (tests/ControlTintRun.java runs it over photos, looks and crests).
 */
final class ControlTint {
    private ControlTint() { }

    /** the approved picture: the photo behind the glass keeps this much of its light and has more of its colour; a light look's glass is this far on the way to white */
    static final float LIGHT = 0.56f, COLOUR = 1.55f, FROST = 0.3f, FROST_COLOUR = 1.25f;
    /** the veil the page has over the photo where its blocks stand (ControlCenter.Behind) */
    static final float VEIL = 0.45f;
    /** the soft light over a block, from its top corner: white, this strong at the corner, at MID of the way and at the end */
    static final int[] FALL = {0x33FFFFFF, 0x14FFFFFF, 0x24FFFFFF};
    static final float MID = 0.42f;

    /** the home's small blurred copy (GlassSource) as the glass has it: under the page's veil, richer, and as dark (or as pale) as the quiet words of the look need to be read on it */
    static int[] glass(int[] px, GlassStyle.Look l) { return glass(px, l, VEIL); }

    /** the same on a page with another veil over its photo, or none (0: «الملعب», R-1110) */
    static int[] glass(int[] px, GlassStyle.Look l, float pageVeil) {
        int veil = Math.round(pageVeil * 255) << 24 | l.scrim & 0x00FFFFFF;
        int[] out = new int[px.length];
        for (int i = 0; i < px.length; i++) out[i] = rich(GlassStyle.over(veil, px[i] | 0xFF000000), l.light ? FROST_COLOUR : COLOUR);
        float k = share(GlassStyle.bounds(out), l);
        for (int i = 0; i < out.length; i++) out[i] = toned(out[i], k, l.light);
        return out;
    }

    /** R-1110 «الملعب»'s glass: whose quiet words it is made for (0.78 of the page's ink over a ground at the limit; src/sports.js, #fs) */
    static GlassStyle.Look sport(boolean light) {
        GlassStyle.Look l = light ? GlassStyle.LIGHT : GlassStyle.DARK;
        return light ? l : new GlassStyle.Look(l.light, l.base, l.scrim, l.scrimMin, l.text, 0xFFD8D4CD, l.accent, l.warn, l.panel, l.line, l.dialog, l.focus, l.onFocus, l.onFocusSub, l.hint, l.ring);
    }

    /** how much of the photo's own light stays: the approved picture's, or as much less as {@link GlassStyle#MIN_CONTRAST} asks over the hardest of its colours */
    static float share(int[] bounds, GlassStyle.Look l) {
        for (float k = l.light ? 1 - FROST : LIGHT; k > 0.04f; k -= 0.02f) if (reads(bounds, k, l)) return k;
        return 0.04f;
    }

    private static boolean reads(int[] bounds, float k, GlassStyle.Look l) {
        for (int b : bounds) {
            int c = toned(b, k, l.light);
            for (int over : new int[] {FALL[0], FALL[1]}) if (GlassStyle.contrast(l.sub, GlassStyle.over(over, c)) < GlassStyle.MIN_CONTRAST) return false;
        }
        return true;
    }

    private static int toned(int c, float k, boolean light) {
        int out = 0xFF000000;
        for (int s = 16; s >= 0; s -= 8) out |= Math.round((c >> s & 255) * k + (light ? 255 * (1 - k) : 0)) << s;
        return out;
    }

    private static int rich(int c, float s) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        float y = 0.213f * r + 0.715f * g + 0.072f * b;
        return 0xFF000000 | clamp(y + (r - y) * s) << 16 | clamp(y + (g - y) * s) << 8 | clamp(y + (b - y) * s);
    }

    private static int clamp(float v) { return Math.max(0, Math.min(255, Math.round(v))); }

    /** the colour in the middle of a part of the glass (all in parts of the picture) */
    static int at(int[] px, int w, int h, float x, float y) { return px[Math.max(0, Math.min(h - 1, (int) (y * h))) * w + Math.max(0, Math.min(w - 1, (int) (x * w)))]; }

    // ---------------------------------------------------------------- a crest with nothing round it

    /** a crest is seen on its ground when this much of it stands out: by its light (a contrast) or by its colour (a distance) */
    static final double SEEN = 0.4, STEP = 1.7, FAR = 62;

    /**
     * The soft spot to lay under a crest so that it is seen on the glass: 0 when it is seen as it is (most are), else white (or black) with the least
     * alpha that does it, never more than half. {@code px}: the crest; {@code ground}: the glass under it.
     */
    static int spot(int[] px, int ground) {
        if (seen(px, ground) >= SEEN) return 0;
        for (int a = 0x14; a <= 0x80; a += 0x0C) for (int ink : new int[] {0xFFFFFF, 0}) if (seen(px, GlassStyle.over(a << 24 | ink, ground)) >= SEEN) return a << 24 | ink;
        return seen(px, GlassStyle.over(0x80FFFFFF, ground)) >= seen(px, GlassStyle.over(0x80000000, ground)) ? 0x80FFFFFF : 0x80000000;
    }

    /** the part of the crest that stands out from this ground */
    static double seen(int[] px, int ground) {
        int all = 0, good = 0;
        double[] under = lab(ground);
        for (int c : px) {
            if (c >>> 24 < 200) continue;
            all++;
            if (GlassStyle.contrast(c | 0xFF000000, ground) >= STEP || far(lab(c), under) >= FAR) good++;
        }
        return all == 0 ? 1 : good / (double) all;
    }

    /** how far two colours are for the eye (CIE 1976) */
    private static double far(double[] p, double[] q) {
        return Math.sqrt((p[0] - q[0]) * (p[0] - q[0]) + (p[1] - q[1]) * (p[1] - q[1]) + (p[2] - q[2]) * (p[2] - q[2]));
    }

    private static double[] lab(int c) {
        double r = lin(c >> 16 & 255), g = lin(c >> 8 & 255), b = lin(c & 255);
        double x = f((0.4124 * r + 0.3576 * g + 0.1805 * b) / 0.9505), y = f(0.2126 * r + 0.7152 * g + 0.0722 * b), z = f((0.0193 * r + 0.1192 * g + 0.9505 * b) / 1.089);
        return new double[] {116 * y - 16, 500 * (x - y), 200 * (y - z)};
    }

    private static double lin(int v) { double s = v / 255.0; return s <= 0.04045 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4); }

    private static double f(double t) { return t > 0.008856 ? Math.cbrt(t) : 7.787 * t + 16 / 116.0; }

    /**
     * The page's small copy of a crest (48 px) k times larger, for a place three times its size: smooth between the points as a photo program does it
     * (Catmull-Rom), and its outline brought back to a firm edge. Nothing sharper is on the TV, and nothing is asked of the network for it.
     */
    static int[] larger(int[] px, int w, int k) {
        int h = px.length / w, W = w * k, H = h * k;
        float[] in = new float[px.length * 4], mid = new float[W * h * 4];
        for (int i = 0; i < px.length; i++) {
            float a = (px[i] >>> 24) / 255f;
            in[i * 4] = a;
            for (int c = 0; c < 3; c++) in[i * 4 + 1 + c] = (px[i] >> 16 - 8 * c & 255) * a;
        }
        float[][] taps = new float[k][];
        for (int s = 0; s < k; s++) taps[s] = taps((s + 0.5f) / k - 0.5f);
        for (int y = 0; y < h; y++) for (int X = 0; X < W; X++) mix(in, mid, (y * W + X) * 4, y * w, 1, X / k, w, taps[X % k], (X % k + 0.5f) / k - 0.5f);
        int[] out = new int[W * H];
        float[] v = new float[4];
        for (int Y = 0; Y < H; Y++) for (int x = 0; x < W; x++) {
            mix(mid, v, 0, x, W, Y / k, h, taps[Y % k], (Y % k + 0.5f) / k - 0.5f);
            float a = Math.max(0, Math.min(1, v[0])), firm = Math.max(0, Math.min(1, (a - 0.5f) * 1.35f + 0.5f));
            if (firm <= 0) continue;
            int p = Math.round(firm * 255) << 24;
            for (int c = 0; c < 3; c++) p |= clamp(v[1 + c] / Math.max(0.05f, a)) << 16 - 8 * c;
            out[Y * W + x] = p;
        }
        return out;
    }

    /** the four neighbours' parts for a point t (-0.5 .. 0.5) beside one */
    private static float[] taps(float t) {
        float u = t < 0 ? t + 1 : t, u2 = u * u, u3 = u2 * u;
        return new float[] {(-u3 + 2 * u2 - u) / 2, (3 * u3 - 5 * u2 + 2) / 2, (-3 * u3 + 4 * u2 + u) / 2, (u3 - u2) / 2};
    }

    private static void mix(float[] from, float[] to, int at, int base, int step, int i, int n, float[] t, float side) {
        int first = side < 0 ? i - 2 : i - 1;
        for (int c = 0; c < 4; c++) {
            float s = 0;
            for (int j = 0; j < 4; j++) s += t[j] * from[(base + Math.max(0, Math.min(n - 1, first + j)) * step) * 4 + c];
            to[at + c] = s;
        }
    }
}
