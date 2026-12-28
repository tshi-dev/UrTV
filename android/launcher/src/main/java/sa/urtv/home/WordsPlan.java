package sa.urtv.home;

/**
 * R-979: the words at the top of the home as it always was (the greeting, the weather, the clock, the date) over a photo as light as they are, or in the light look as dark: how much more of
 * the veil's own colour they need behind them. As «كنبة» and «tvOS» do it (TvosPlan.patches): measured on the photo, one wide soft fade from their corner, never a spot
 * behind a word; a photo they read on gets none and looks as before. No Android in here: tests/WordsPlanRun.java.
 */
final class WordsPlan {
    private WordsPlan() { }

    /** the small copy of the photo it is measured on, and the shade's own size */
    static final int W = 480, H = 270, SW = 240, SH = 135;
    /** the least contrast asked for (WCAG): the small lines, and the large digits */
    static final float WORDS = 4.2f, DIGITS = 3f;
    /** how far the shade fades out past the words (px of 1080), and as much more as it is strong */
    static final int FADE = 700, FADE_MORE = 600;
    static final float MOST = 0.86f;

    /** one line of words: {left, top, right, bottom} in px of 1920 x 1080, its colour, the contrast it asks for */
    static final class Line {
        final int l, t, r, b, ink;
        final float ask;
        Line(int l, int t, int r, int b, int ink, float ask) { this.l = l; this.t = t; this.r = r; this.b = b; this.ink = ink; this.ask = ask; }
        /** the minute moves a line's edge by a few px: the same line */
        @Override public boolean equals(Object o) {
            if (!(o instanceof Line)) return false;
            Line x = (Line) o;
            return Math.abs(l - x.l) < 24 && Math.abs(t - x.t) < 6 && Math.abs(r - x.r) < 24 && Math.abs(b - x.b) < 6 && ink == x.ink && ask == x.ask;
        }
        @Override public int hashCode() { return ink; }
    }

    /** the veil's alpha at {@code y} (0 to 1 down the screen): its stops stand at even steps */
    static float veil(int[] stops, float y) {
        float at = Math.max(0f, Math.min(1f, y)) * (stops.length - 1);
        int i = Math.min(stops.length - 2, (int) at);
        return ((stops[i] >>> 24) * (1 - (at - i)) + (stops[i + 1] >>> 24) * (at - i)) / 255f;
    }

    /** how much of {@code tint} one line needs over the photo ({@code px}, W x H) under the dimming and the veil: 0 none. One pixel in twenty may be worse, as the eye reads a line and not a point */
    static float need(int[] px, Line n, int[] veil, float dim) {
        int x0 = clamp(n.l * W / 1920, W - 1), x1 = Math.max(x0 + 1, clamp((n.r * W + 1919) / 1920, W)), y0 = clamp(n.t * H / 1080, H - 1), y1 = Math.max(y0 + 1, clamp((n.b * H + 1079) / 1080, H));
        int tint = veil[0] & 0xFFFFFF, c = 0;
        boolean lightInk = CouchPlan.lum(n.ink & 0xFFFFFF) > CouchPlan.lum(tint);
        long[] by = new long[(x1 - x0) * (y1 - y0)];
        for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) {
            int p = TvosPlan.mix(TvosPlan.mix(px[y * W + x], 0, dim), tint, veil(veil, (y + 0.5f) / H));
            by[c++] = (long) (CouchPlan.lum(p) * 1e6f) << 24 | p;
        }
        java.util.Arrays.sort(by);
        int p = (int) (by[lightInk ? c - 1 - c / 20 : c / 20] & 0xFFFFFF);
        for (int k = 0; k * 0.02f <= MOST; k++) if (CouchPlan.contrast(CouchPlan.lum(TvosPlan.mix(p, tint, k * 0.02f)), CouchPlan.lum(n.ink & 0xFFFFFF)) >= n.ask) return k * 0.02f;
        return MOST;
    }

    /** the shade as alphas (0 to 255) of the veil's colour, SW x SH over the whole screen; null when every line reads as it is */
    static byte[] shade(int[] px, Line[] lines, int[] veil, float dim) {
        float most = 0f;
        int l = 1920, t = 1080, r = 0, b = 0;
        for (Line n : lines) {
            float need = need(px, n, veil, dim);
            if (need <= 0f) continue;
            most = Math.max(most, need);
            l = Math.min(l, n.l); t = Math.min(t, n.t); r = Math.max(r, n.r); b = Math.max(b, n.b);
        }
        if (most <= 0f) return null;
        t = 0;   // up to the screen's top and to the side they stand at: no lit corner is left over
        if (l > 960) r = 1920; else if (r < 960) l = 0;
        float far = FADE + FADE_MORE * most;
        byte[] out = new byte[SW * SH];
        for (int y = 0; y < SH; y++) for (int x = 0; x < SW; x++) {
            float cx = (x + 0.5f) * 1920 / SW, cy = (y + 0.5f) * 1080 / SH, dx = Math.max(0f, Math.max(l - 12 - cx, cx - r - 12)), dy = Math.max(0f, cy - b - 8);
            float u = Math.min(1f, (float) Math.sqrt(dx * dx + dy * dy * 1.6f) / far);
            out[y * SW + x] = (byte) Math.round(255 * most * (1f - u * u * u * (u * (6f * u - 15f) + 10f)));
        }
        return out;
    }

    /**
     * R-1026: the thin bar at the top edge before the adhan: its gold lay on the photo alone, so its pale words vanished over a pale photo and in the light look. It has a soft shade of its
     * own under the gold (dark; cream in the light look), and with the focus, while the adhan plays, it is solid gold with dark words.
     */
    static int strip(boolean light, boolean held) { return held ? 0xE6DCB86F : TvosPlan.over(light ? 0xB3FFF9EC : 0xB80F0E14, 0x57DCB86F); }
    static int stripInk(boolean light, boolean held) { return held || light ? 0xFF1A1408 : 0xFFFFE9B8; }

    private static int clamp(int v, int most) { return Math.max(0, Math.min(most, v)); }
}
