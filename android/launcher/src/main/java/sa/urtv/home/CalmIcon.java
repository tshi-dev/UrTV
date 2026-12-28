package sa.urtv.home;

/**
 * 4.4 «ألوان الأيقونات»: «لون واحد هادي». An app's own picture, as the home has it already, in one calm form for all: its mark in soft white on one
 * dark tile. Nothing is drawn anew and no logo is ours: the mark is where the app's picture differs from its own ground. A picture with no plain
 * ground (a photo, a game's scene) is not cut: calm() says so and the caller takes the app's icon, or the same picture without its colours (grey()).
 * Whole numbers of one picture, no Android class: the loader's thread, once an app, kept with the other art (tests/calm_icon_test.py).
 */
final class CalmIcon {
    private CalmIcon() { }

    /** the tile under every mark, and the mark */
    static final int TILE = 0xE62B3038, MARK = 0xFFF4F4F2;

    /** the settings' answer in the fragment (Prefs: only when it is on) */
    static boolean on(String fragment) { return fragment != null && ("&" + fragment + "&").contains("&icons=calm&"); }

    private static final int NEAR = 26;   // a pixel this close to the ground is the ground

    /** the picture in the calm form, w x h ARGB as it came; null when its mark cannot be told from its ground */
    static int[] calm(int[] px, int w, int h) {
        if (px == null || w < 8 || h < 8 || px.length < w * h) return null;
        // the ground: a ring near the edge, the corners off (a rounded picture has none)
        int in = Math.max(1, Math.round(Math.min(w, h) * 0.05f)), cx = w / 6, cy = h / 6, step = Math.max(1, (w + h) / 160), n = 0, all = 0;
        double[][] ring = new double[4 * (w + h) / step + 8][];
        for (int x = cx; x < w - cx; x += step) for (int y : new int[] {in, h - 1 - in}) { all++; int p = px[y * w + x]; if (p >>> 24 >= 200) ring[n++] = at(p, x, y, w, h); }
        for (int y = cy; y < h - cy; y += step) for (int x : new int[] {in, w - 1 - in}) { all++; int p = px[y * w + x]; if (p >>> 24 >= 200) ring[n++] = at(p, x, y, w, h); }
        if (n < all * 6 / 10) return bare(px, w, h);
        double[][] ground = plane(ring, n);
        int[] out = ground == null ? null : cut(px, w, h, ground, true);
        return out != null ? out : white(px, w, h);
    }

    /** a picture with nothing at its edge: its own shape is the mark, unless it is a plate with the mark on it */
    private static int[] bare(int[] px, int w, int h) {
        int[] count = new int[4096];
        int seen = 0, l = w, t = h, r = -1, b = -1;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int p = px[y * w + x];
            if (p >>> 24 < 128) continue;
            seen++;
            count[(p >> 12 & 0xF00) | (p >> 8 & 0xF0) | (p >> 4 & 0xF)]++;
            if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > b) b = y;
        }
        if (seen < w * h / 200) return null;
        int most = 0;
        for (int i = 1; i < 4096; i++) if (count[i] > count[most]) most = i;
        double[][] own = new double[3][3];
        own[0][0] = (most >> 8) * 17; own[1][0] = (most >> 4 & 15) * 17; own[2][0] = (most & 15) * 17;
        if (seen > (r - l + 1) * (b - t + 1) * 0.6) { int[] out = cut(px, w, h, own, true); if (out != null) return out; }   // a plate
        int[] out = new int[w * h];
        for (int i = 0; i < out.length; i++) {
            float a = (px[i] >>> 24) / 255f, d = Math.min(1f, far(px[i], own, 0, 0) / 160f);
            out[i] = over(a * (1f - 0.5f * d), 1f);   // its second colour a little quieter, so the parts of the mark stay apart
        }
        return out;
    }

    private static double[] at(int p, int x, int y, int w, int h) { return new double[] {p >> 16 & 255, p >> 8 & 255, p & 255, x / (double) w - 0.5, y / (double) h - 0.5}; }

    /** each colour as a + bx + cy (a gradient is a plain ground too), what stands on the edge left out; null: the edge is no plain ground */
    private static double[][] plane(double[][] s, int n) {
        boolean[] off = new boolean[n];
        double[] mid = new double[3];   // the first guess: the middle of each colour, so a mark that reaches the edge does not pull it
        for (int c = 0; c < 3; c++) { double[] v = new double[n]; for (int i = 0; i < n; i++) v[i] = s[i][c]; java.util.Arrays.sort(v); mid[c] = v[n / 2]; }
        double[][] g = {{mid[0], 0, 0}, {mid[1], 0, 0}, {mid[2], 0, 0}};
        int good = 0;
        for (int turn = 0; turn < 3; turn++) {
            double most = turn == 0 ? 90 : NEAR;
            good = 0;
            for (int i = 0; i < n; i++) { off[i] = apart(s[i], g) > most; if (!off[i]) good++; }
            if (good < n * 6 / 10) return null;
            double x = 0, y = 0;
            for (int i = 0; i < n; i++) if (!off[i]) { x += s[i][3]; y += s[i][4]; }
            x /= good; y /= good;
            for (int c = 0; c < 3; c++) {
                double m = 0, xx = 1e-6, yy = 1e-6, xy = 0, xv = 0, yv = 0;
                for (int i = 0; i < n; i++) if (!off[i]) m += s[i][c];
                m /= good;
                for (int i = 0; i < n; i++) if (!off[i]) { double dx = s[i][3] - x, dy = s[i][4] - y, dv = s[i][c] - m; xx += dx * dx; yy += dy * dy; xy += dx * dy; xv += dx * dv; yv += dy * dv; }
                double det = xx * yy - xy * xy;
                if (det < 1e-9) { g[c][0] = m; g[c][1] = g[c][2] = 0; continue; }
                g[c][1] = (xv * yy - yv * xy) / det; g[c][2] = (yv * xx - xv * xy) / det; g[c][0] = m - g[c][1] * x - g[c][2] * y;
            }
        }
        good = 0;
        for (int i = 0; i < n; i++) if (apart(s[i], g) <= NEAR) good++;
        return good < n * 6 / 10 ? null : g;
    }

    private static double apart(double[] s, double[][] g) {
        double d = 0;
        for (int c = 0; c < 3; c++) d = Math.max(d, Math.abs(s[c] - g[c][0] - g[c][1] * s[3] - g[c][2] * s[4]));
        return d;
    }

    private static float far(int p, double[][] g, double x, double y) {
        double d = 0;
        for (int c = 0; c < 3; c++) d = Math.max(d, Math.abs((p >> 16 - 8 * c & 255) - Math.max(0, Math.min(255, g[c][0] + g[c][1] * x + g[c][2] * y))));
        return (float) d;
    }

    /** the mark by how far each pixel is from the ground; {@code sure}: null when there is too little of it, too much, or it is all half tones (a scene) */
    private static int[] cut(int[] px, int w, int h, double[][] g, boolean sure) {
        int[] count = new int[256];
        int marked = 0, area = 0;
        float[] d = new float[w * h];
        for (int y = 0, i = 0; y < h; y++) for (int x = 0; x < w; x++, i++) {
            if (px[i] >>> 24 < 40) continue;
            area++;
            d[i] = far(px[i], g, x / (double) w - 0.5, y / (double) h - 0.5);
            if (d[i] > NEAR) { marked++; count[(int) d[i]]++; }
        }
        if (area == 0 || marked < area / 150) return null;
        int top = 255;
        for (int left = marked / 5; top > NEAR && (left -= count[top]) > 0; top--) { }   // the mark's own colour: a fifth of it is farther
        if (top < 45) return null;   // a mark hardly there
        float lo = NEAR * 0.5f, hi = Math.max(lo + 20, top * 0.62f), sum = 0, half = 0;
        int[] out = new int[w * h];
        for (int i = 0; i < out.length; i++) {
            float a = (px[i] >>> 24) / 255f, s = Math.max(0f, Math.min(1f, (d[i] - lo) / (hi - lo)));
            s = s * s * (3 - 2 * s);
            sum += s * a;
            if (s > 0.12f && s < 0.88f) half += a;
            out[i] = over(s, a);
        }
        if (sure && (sum > area * 0.66f || half > marked * 0.62f || edge(out, w, h) > 0.06f)) return null;
        second(px, d, out, w, h);
        return out;
    }

    /** how much of the edge the mark covers: a mark stands inside its tile, what runs over the edge is the ground's own drawing */
    private static float edge(int[] out, int w, int h) {
        int n = 0, on = 0;
        for (int x = 0; x < w; x++) for (int y : new int[] {1, h - 2}) { n++; if ((out[y * w + x] & 255) > 130) on++; }
        for (int y = 0; y < h; y++) for (int x : new int[] {1, w - 2}) { n++; if ((out[y * w + x] & 255) > 130) on++; }
        return on / (float) n;
    }

    /** a white mark on a ground of many colours: only its white is taken; null when there is none, or white is no mark here */
    private static int[] white(int[] px, int w, int h) {
        int[] out = new int[w * h];
        int area = 0;
        float sum = 0, half = 0;
        for (int i = 0; i < out.length; i++) {
            int p = px[i], least = Math.min(p >> 16 & 255, Math.min(p >> 8 & 255, p & 255));
            float a = (p >>> 24) / 255f, s = Math.max(0f, Math.min(1f, (least - 165) / 65f));
            if (a > 0.2f) area++;
            sum += s * a;
            if (s > 0.12f && s < 0.88f) half += a;
            out[i] = over(s, a);
        }
        return sum < area * 0.02f || sum > area * 0.45f || half > sum * 0.5f || edge(out, w, h) > 0.02f ? null : out;
    }

    /** a mark of two colours that touch (a black shape with a white one in it): the smaller one is quieter, else both are one white and the shape is lost */
    private static void second(int[] px, float[] d, int[] out, int w, int h) {
        int[] count = new int[4096];
        int marked = 0, most = 0;
        for (int i = 0; i < d.length; i++) if ((out[i] & 255) > 200) { marked++; int p = px[i], k = (p >> 12 & 0xF00) | (p >> 8 & 0xF0) | (p >> 4 & 0xF); if (++count[k] > count[most]) most = k; }
        double[][] first = {{(most >> 8) * 17, 0, 0}, {(most >> 4 & 15) * 17, 0, 0}, {(most & 15) * 17, 0, 0}};
        boolean[] other = new boolean[w * h];
        int n = 0;
        for (int i = 0; i < d.length; i++) if ((out[i] & 255) > 200 && far(px[i], first, 0, 0) > 130) { other[i] = true; n++; }
        if (n < marked / 25) return;
        int rim = 0, touch = 0;
        for (int y = 2; y < h - 2; y++) for (int x = 2; x < w - 2; x++) {
            int i = y * w + x;
            if (!other[i]) continue;
            for (int j : new int[] {i - 2, i + 2, i - 2 * w, i + 2 * w}) if (!other[j]) { rim++; if ((out[j] & 255) > 200) touch++; }
        }
        if (touch < rim * 0.3f) return;
        for (int i = 0; i < d.length; i++) if ((out[i] & 255) > 60) {
            float q = Math.max(0f, Math.min(1f, (far(px[i], first, 0, 0) - 100) / 60f)), s = ((out[i] & 255) - (TILE & 255)) / (float) ((MARK & 255) - (TILE & 255));
            if (q > 0) out[i] = over(s * (1 - 0.62f * q), (px[i] >>> 24) / 255f);
        }
    }

    /** the mark at strength s over the tile, the whole at a */
    private static int over(float s, float a) {
        int al = Math.round(((TILE >>> 24) + (255 - (TILE >>> 24)) * s) * a);
        return al << 24 | mix(16, s) << 16 | mix(8, s) << 8 | mix(0, s);
    }

    private static int mix(int at, float s) { int t = TILE >> at & 255; return Math.round(t + ((MARK >> at & 255) - t) * s); }

    /** the picture without its colours, from the tile's own dark to the mark's white: for one that is a scene and has no mark to take */
    static int[] grey(int[] px, int w, int h) {
        int[] out = new int[w * h];
        for (int i = 0; i < out.length; i++) {
            int p = px[i];
            float l = (0.30f * (p >> 16 & 255) + 0.59f * (p >> 8 & 255) + 0.11f * (p & 255)) / 255f;
            out[i] = over(l * 0.86f, (p >>> 24) / 255f);
        }
        return out;
    }
}
